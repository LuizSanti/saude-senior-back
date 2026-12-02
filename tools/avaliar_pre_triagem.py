#!/usr/bin/env python3
"""Runs the versioned synthetic cases against POST /pre-triagens."""

import argparse
import csv
import json
import os
import sys
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path


CASES_PATH = Path(__file__).resolve().parents[1] / "db" / "pre_triagem_casos.csv"
LOOPBACK_HOSTS = {"localhost", "127.0.0.1", "::1"}


def normalize(value):
    decomposed = unicodedata.normalize("NFD", value)
    return "".join(char for char in decomposed if unicodedata.category(char) != "Mn").lower()


def parse_names(value):
    return {normalize(name.strip()) for name in value.split("|") if name.strip()}


def load_cases():
    with CASES_PATH.open(encoding="utf-8", newline="") as source:
        return list(csv.DictReader(source, delimiter=";"))


def main():
    parser = argparse.ArgumentParser(
        description=(
            "Envia os 30 casos sintéticos ao endpoint. Use somente uma API local "
            "ou ambiente isolado de teste: as requisições são persistidas."
        )
    )
    parser.add_argument("--base-url", required=True, help="URL base da API")
    parser.add_argument("--timeout", type=float, default=20, help="Timeout por caso em segundos")
    parser.add_argument(
        "--allow-remote",
        action="store_true",
        help="Permite host remoto; use apenas staging isolado, nunca produção",
    )
    parser.add_argument(
        "--report",
        type=Path,
        help="Arquivo CSV de resultados (não inclui os textos dos sintomas)",
    )
    args = parser.parse_args()

    token = os.environ.get("PRE_TRIAGEM_TEST_TOKEN")
    if not token:
        parser.error("Defina PRE_TRIAGEM_TEST_TOKEN com token de uma conta paciente de teste.")

    parsed_url = urllib.parse.urlparse(args.base_url)
    if parsed_url.scheme not in {"http", "https"} or not parsed_url.netloc:
        parser.error("--base-url deve ser uma URL http(s) completa.")
    if parsed_url.hostname not in LOOPBACK_HOSTS and not args.allow_remote:
        parser.error(
            "O host não é local. Use --allow-remote somente para um staging isolado "
            "com paciente de teste; nunca execute em produção."
        )
    if args.timeout <= 0:
        parser.error("--timeout deve ser maior que zero.")

    endpoint = args.base_url.rstrip("/") + "/pre-triagens"
    resultados = []
    aprovados = 0

    for caso in load_cases():
        payload = {
            "descricao": caso["descricao"],
            "duracao": caso["duracao"],
            "intensidade": int(caso["intensidade"]),
            "faixaEtaria": caso["faixa_etaria"],
        }
        request = urllib.request.Request(
            endpoint,
            data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
            headers={
                "Authorization": "Bearer " + token,
                "Content-Type": "application/json",
                "Accept": "application/json",
            },
            method="POST",
        )

        resultado = {
            "id": caso["id"],
            "esperadas": caso["especialidades_esperadas"],
            "aceitaveis": caso["especialidades_aceitaveis"],
            "prioridade_esperada": caso["nivel_prioridade"],
            "especialidades_obtidas": "",
            "prioridade_obtida": "",
            "origem": "",
            "aceito": "nao",
            "erro": "",
        }

        try:
            with urllib.request.urlopen(request, timeout=args.timeout) as response:
                body = response.read().decode("utf-8")
            data = json.loads(body)
            specialties = data.get("especialidades")
            if not isinstance(specialties, list):
                raise ValueError("campo especialidades ausente ou inválido")
            names = {
                normalize(item["nome"])
                for item in specialties
                if isinstance(item, dict) and isinstance(item.get("nome"), str)
            }
            acceptable = parse_names(caso["especialidades_aceitaveis"])
            priority = data.get("nivelPrioridade", "")
            passed = bool(names) and names.issubset(acceptable) and (
                priority == caso["nivel_prioridade"]
            )
            resultado.update(
                especialidades_obtidas="|".join(sorted(names)),
                prioridade_obtida=str(priority),
                origem=str(data.get("origem", "")),
                aceito="sim" if passed else "nao",
            )
            aprovados += int(passed)
        except urllib.error.HTTPError as error:
            resultado["erro"] = "HTTP_" + str(error.code)
            error.close()
        except urllib.error.URLError as error:
            resultado["erro"] = "CONEXAO_" + str(error.reason)
        except TimeoutError:
            resultado["erro"] = "TIMEOUT"
        except (json.JSONDecodeError, UnicodeDecodeError):
            resultado["erro"] = "RESPOSTA_JSON_INVALIDA"
        except (AttributeError, KeyError, TypeError, ValueError):
            resultado["erro"] = "RESPOSTA_FORA_DO_CONTRATO"

        resultados.append(resultado)
        status = "OK" if resultado["aceito"] == "sim" else "FALHOU"
        detalhes = " ".join(
            value for value in (
                "prioridade=" + resultado["prioridade_obtida"]
                if resultado["prioridade_obtida"] else "",
                "especialidades=" + resultado["especialidades_obtidas"]
                if resultado["especialidades_obtidas"] else "",
                "origem=" + resultado["origem"] if resultado["origem"] else "",
                "erro=" + resultado["erro"] if resultado["erro"] else "",
            ) if value
        )
        print(f"{caso['id']} {status} {detalhes}".rstrip())

    total = len(resultados)
    taxa = (aprovados / total * 100) if total else 0
    print(f"Resultado: {aprovados}/{total} aceitos ({taxa:.1f}%). Meta: 80%.")

    if args.report:
        with args.report.open("w", encoding="utf-8-sig", newline="") as destination:
            writer = csv.DictWriter(destination, fieldnames=resultados[0].keys(), delimiter=";")
            writer.writeheader()
            writer.writerows(resultados)
        print("Relatório salvo em: " + str(args.report))

    return 0 if total and taxa >= 80 else 1


if __name__ == "__main__":
    sys.exit(main())
