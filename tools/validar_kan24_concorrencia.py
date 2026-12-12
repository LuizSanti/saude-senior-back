#!/usr/bin/env python3
"""Teste de escrita exclusivamente na API LOCAL, com contas e horários de teste."""
import argparse
import concurrent.futures
import datetime as dt
import getpass
import json
import threading
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:8080"


class SemRedirecionamento(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def request(method, path, token, body=None):
    req = urllib.request.Request(BASE + path, method=method,
        headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"},
        data=None if body is None else json.dumps(body).encode())
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), SemRedirecionamento())
    try:
        with opener.open(req, timeout=30) as res:
            raw = res.read()
            return res.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as exc:
        return exc.code, None


def paralelo(a, b):
    barreira = threading.Barrier(2)
    def executar(fn):
        barreira.wait(timeout=5)
        return fn()
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        fa, fb = pool.submit(executar, a), pool.submit(executar, b)
        return fa.result(), fb.result()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("profissional", "clinica", "especialidade"):
        parser.add_argument("--" + name, required=True, type=int)
    parser.add_argument("--data", required=True, type=dt.date.fromisoformat)
    parser.add_argument("--hora", required=True, type=dt.time.fromisoformat)
    args = parser.parse_args()
    if min(args.profissional, args.clinica, args.especialidade) <= 0:
        parser.error("IDs devem ser positivos")
    if args.data <= dt.date.today() or args.hora.tzinfo or args.hora.second or args.hora.microsecond:
        parser.error("Use data futura e hora HH:MM sem fuso")
    inicio = dt.datetime.combine(args.data, args.hora)
    fim = inicio + dt.timedelta(minutes=30)
    if fim.date() != args.data:
        parser.error("O intervalo nao pode atravessar meia-noite")
    print("Este teste cria uma disponibilidade e pode criar um agendamento. Use somente banco local e dados sinteticos.")
    if input("Confirma horario livre e contas de teste? Digite SIM: ") != "SIM":
        raise SystemExit("Cancelado sem enviar requisicoes.")
    profissional = getpass.getpass("Token PROFISSIONAL (proprietario) ou ADMIN: ").strip()
    paciente = getpass.getpass("Token PACIENTE de teste: ").strip()
    if not profissional or not paciente:
        raise SystemExit("Tokens obrigatorios.")
    payload = {"profissionalId": args.profissional, "clinicaId": args.clinica,
        "especialidadeId": args.especialidade, "data": args.data.isoformat(),
        "horaInicio": inicio.strftime("%H:%M"), "horaFim": fim.strftime("%H:%M")}
    criar = lambda: request("POST", "/disponibilidades", profissional, payload)
    resultados = paralelo(criar, criar)
    print("Cadastro concorrente:", [r[0] for r in resultados])
    if sorted(r[0] for r in resultados) != [201, 409]:
        raise SystemExit("FALHA: esperado 201 e 409. Confira os registros gerados antes de repetir.")
    slots = next(r[1] for r in resultados if r[0] == 201)
    if not isinstance(slots, list) or len(slots) != 1 or not slots[0].get("id"):
        raise SystemExit("FALHA: retorno de cadastro inesperado.")
    id_slot = int(slots[0]["id"])
    print("ID de disponibilidade para conferência:", id_slot)
    agendar = lambda: request("POST", "/agendamentos", paciente, {"disponibilidadeId": id_slot})
    inativar = lambda: request("PATCH", f"/disponibilidades/{id_slot}/inativar", profissional)
    a, b = paralelo(agendar, inativar)
    print("Agendamento:", a[0], "Inativacao:", b[0])
    if (a[0], b[0]) not in ((201, 409), (409, 204)):
        raise SystemExit("FALHA: esperado (201,409) ou (409,204). Confira o banco.")
    if a[0] == 201 and isinstance(a[1], dict):
        print("ID de agendamento:", a[1].get("id"))
    print("PASSOU: confira a persistencia pelo ID impresso. Nenhum registro foi removido.")


if __name__ == "__main__":
    main()
