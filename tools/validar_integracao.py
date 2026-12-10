"""Validação de integração sem dependências externas. Utilize somente contas de teste.
Por padrão não escreve dados. --escrita exige dois pacientes sintéticos e um horário livre.
"""
import argparse
import concurrent.futures
import datetime as dt
import json
import os
import sys
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, build_opener, HTTPRedirectHandler


class SemRedirecionamento(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


OPENER = build_opener(SemRedirecionamento())


def exigir(condicao, mensagem):
    if not condicao:
        raise AssertionError(mensagem)


def api(base, caminho, metodo='GET', token=None, dados=None, bruto=None):
    headers = {'Accept': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    corpo = None
    if dados is not None or bruto is not None:
        headers['Content-Type'] = 'application/json'
        corpo = bruto if bruto is not None else json.dumps(dados).encode('utf-8')
    req = Request(base + caminho, data=corpo, method=metodo, headers=headers)
    try:
        with OPENER.open(req, timeout=90) as resposta:
            status, raw = resposta.status, resposta.read()
    except HTTPError as erro:
        status, raw = erro.code, erro.read()
    except (URLError, TimeoutError) as erro:
        raise RuntimeError('Falha de rede ou timeout; verifique a URL e o servidor.') from erro
    try:
        body = json.loads(raw) if raw else None
    except (ValueError, UnicodeError):
        body = None
    return status, body


def checar(rotulo, resultado, esperado, tipo=None, campos=()):
    status, body = resultado
    exigir(status == esperado, f'{rotulo}: esperado {esperado}, recebido {status}')
    if tipo:
        exigir(isinstance(body, tipo), f'{rotulo}: formato de resposta inesperado')
    if campos:
        exigir(isinstance(body, dict) and all(k in body for k in campos),
               f'{rotulo}: campos obrigatórios ausentes')
    print(f'OK {rotulo}: HTTP {status}', flush=True)
    return body


def login(base, sufixo, perfil="PACIENTE"):
    email = os.environ.get('TEST_EMAIL_' + sufixo)
    senha = os.environ.get('TEST_SENHA_' + sufixo)
    exigir(email and senha, f'Configure TEST_EMAIL_{sufixo} e TEST_SENHA_{sufixo}.')
    body = checar('Login ' + sufixo, api(base, '/auth/login', 'POST', dados={'email': email, 'senha': senha}),
                  200, dict, ('token', 'tipoUsuario'))
    exigir(body['tipoUsuario'] == perfil and isinstance(body['token'], str) and body['token'],
           f'Use uma conta sintética com perfil {perfil}.')
    return body['token']


def lista_me(base, token, rotulo):
    return checar(rotulo, api(base, '/agendamentos/me', token=token), 200, list)


def disponiveis(base, token, data):
    return checar('Disponibilidades', api(base, '/disponibilidades?' + urlencode({'data': data, 'demonstrativo': 'false'}), token=token), 200, list)


def validar(args):
    base = args.url.rstrip('/')
    url = urlsplit(base)
    exigir(url.scheme in ('http', 'https') and url.hostname and not url.username and not url.password
           and not url.query and not url.fragment, 'URL base inválida.')
    local = url.hostname in ('localhost', '127.0.0.1', '::1')
    exigir(local or url.scheme == 'https', 'Use HTTPS em ambientes remotos.')
    exigir(not (args.escrita or args.perfis) or local or args.permitir_escrita_remota,
           'Escrita ou testes de perfis remotos bloqueados. Use homologação e autorização explícita.')
    checar('API pública: especialidades', api(base, '/especialidades'), 200, list)
    checar('Perfil sem token', api(base, '/pacientes/me'), 401, dict, ('erro',))
    checar('Token inválido', api(base, '/pacientes/me', token='token-invalido-teste'), 401, dict, ('erro',))
    if not args.autenticado and not args.escrita and not args.perfis:
        return
    a = login(base, 'A')
    perfil_a = checar('Perfil A', api(base, '/pacientes/me', token=a), 200, dict,
                    ('id', 'nome', 'email', 'telefone', 'dataNascimento', 'sexo', 'observacoes'))
    exigir(not any(k in perfil_a for k in ('senha', 'senhaHash', 'password')), 'Perfil expõe segredo.')
    for caminho in ('/pacientes', '/pacientes/' + str(perfil_a['id']), '/usuarios', '/agendamentos/admin'):
        checar('Paciente proibido: ' + caminho, api(base, caminho, token=a), 403, dict, ('erro',))
    for caminho in ('/clinicas', '/profissionais', '/especialidades'):
        itens = checar('Catálogo ' + caminho, api(base, caminho, token=a), 200, list)
        if caminho == '/profissionais':
            exigir(all('cpf' not in x and 'senhaHash' not in x for x in itens), 'Catálogo expõe CPF ou hash.')
    lista_me(base, a, 'Histórico A')
    if args.perfis:
        profissional = login(base, 'PROF', 'PROFISSIONAL')
        admin = login(base, 'ADMIN', 'ADMIN')
        for token, rotulo in ((profissional, 'Profissional'), (admin, 'Admin')):
            checar(rotulo + ' sem acesso a perfil paciente', api(base, '/pacientes/me', token=token), 403, dict, ('erro',))
            checar(rotulo + ' sem acesso a histórico paciente', api(base, '/agendamentos/me', token=token), 403, dict, ('erro',))
        checar('Profissional: agenda própria', api(base, '/agendamentos/profissional/me', token=profissional), 200, list)
        checar('Profissional: acesso administrativo proibido', api(base, '/pacientes', token=profissional), 403, dict, ('erro',))
        checar('Admin: agenda administrativa', api(base, '/agendamentos/admin', token=admin), 200, list)
        checar('Admin: pacientes', api(base, '/pacientes', token=admin), 200, list)
    if args.data:
        dt.date.fromisoformat(args.data)
        disponiveis(base, a, args.data)
    checar('Data obrigatória', api(base, '/disponibilidades', token=a), 400, dict, ('erro',))
    checar('Data inválida', api(base, '/disponibilidades?data=invalida', token=a), 400, dict, ('erro',))
    if not args.escrita:
        return
    exigir(args.data and args.disponibilidade_id and args.disponibilidade_id > 0, 'Informe --data e --disponibilidade-id de um horário sintético livre e futuro.')
    dt.date.fromisoformat(args.data)
    b = login(base, 'B')
    perfil_b = checar('Perfil B', api(base, '/pacientes/me', token=b), 200, dict, ('id',))
    exigir(perfil_a['id'] != perfil_b['id'], 'Use dois pacientes diferentes.')
    checar('Edição administrativa de outro paciente proibida', api(base, '/pacientes/' + str(perfil_b['id']), 'PUT', token=a, dados={}), 403, dict, ('erro',))
    # Requisições inválidas não devem gravar nada.
    checar('JSON inválido', api(base, '/agendamentos', 'POST', token=a, bruto=b'{'), 400, dict, ('erro',))
    checar('Campo obrigatório', api(base, '/agendamentos', 'POST', token=a, dados={}), 400, dict, ('erro', 'erros'))
    checar('ID negativo', api(base, '/agendamentos', 'POST', token=a, dados={'disponibilidadeId': -1}), 400, dict, ('erro', 'erros'))
    slots = disponiveis(base, a, args.data)
    exigir(any(s.get('id') == args.disponibilidade_id and s.get('demonstrativo') is False for s in slots),
           'Horário não está disponível como não demonstrativo. Escolha outro horário de teste.')
    payload = {'disponibilidadeId': args.disponibilidade_id}
    criados = []
    try:
        # Duas requisições concorrentes, mesma disponibilidade, pacientes diferentes.
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as executor:
            futuros = [(token, executor.submit(api, base, '/agendamentos', 'POST', token, payload)) for token in (a, b)]
            respostas = []
            falhas = []
            for token, futuro in futuros:
                try:
                    resultado = futuro.result()
                    respostas.append((token, resultado))
                    if resultado[0] == 201 and isinstance(resultado[1], dict) and isinstance(resultado[1].get('id'), int):
                        criados.append((token, resultado[1]['id']))
                except Exception as exc:
                    falhas.append(type(exc).__name__)
            exigir(not falhas, 'Falha de rede durante a concorrência; verifique manualmente os históricos de teste.')
        exigir(sorted(r[0] for _, r in respostas) == [201, 409], 'Concorrência: esperado um 201 e um 409.')
        exigir(len(criados) == 1, 'Resposta 201 sem identificador válido.')
        print('OK concorrência: um 201 e um 409')
        dono, id_ag = criados[0]
        outro = b if dono == a else a
        criado = next(r[1] for t, r in respostas if t == dono and r[0] == 201)
        exigir(all(k in criado for k in ('id', 'codigoConfirmacao', 'status', 'profissionalId', 'clinicaId', 'especialidadeId', 'inicio', 'fim')), 'Contrato de agendamento incompleto.')
        exigir(criado['status'] == 'CONFIRMADO', 'Status inicial inesperado.')
        print('ID de agendamento sintético:', id_ag)
        checar('Conflito sequencial', api(base, '/agendamentos', 'POST', token=outro, dados=payload), 409, dict, ('erro',))
        exigir(any(x.get('id') == id_ag for x in lista_me(base, dono, 'Histórico do proprietário')), 'Agendamento não persistiu no histórico.')
        exigir(not any(x.get('id') == id_ag for x in lista_me(base, outro, 'Histórico do outro paciente')), 'Histórico expõe agendamento alheio.')
        exigir(not any(x.get('id') == args.disponibilidade_id for x in disponiveis(base, dono, args.data)), 'Horário ocupado continua visível.')
        checar('Cancelamento alheio', api(base, f'/agendamentos/{id_ag}/cancelar', 'PATCH', token=outro), 404, dict, ('erro',))
        cancelado = checar('Cancelamento próprio', api(base, f'/agendamentos/{id_ag}/cancelar', 'PATCH', token=dono), 200, dict, ('status', 'canceladoEm'))
        exigir(cancelado['status'] == 'CANCELADO' and cancelado['canceladoEm'], 'Cancelamento não refletido na resposta.')
        repetido = checar('Cancelamento idempotente', api(base, f'/agendamentos/{id_ag}/cancelar', 'PATCH', token=dono), 200, dict, ('canceladoEm',))
        exigir(repetido['canceladoEm'] == cancelado['canceladoEm'], 'Data de cancelamento mudou.')
        exigir(any(x.get('id') == id_ag and x.get('status') == 'CANCELADO' for x in lista_me(base, dono, 'Histórico após cancelar')), 'Histórico não refletiu cancelamento.')
        exigir(any(x.get('id') == args.disponibilidade_id for x in disponiveis(base, dono, args.data)), 'Horário não foi liberado.')
        criados.clear()
    finally:
        # Não toca em outros registros; limpa apenas agendamentos identificados criados nesta execução.
        for token, identificador in criados:
            try:
                status, _ = api(base, f'/agendamentos/{identificador}/cancelar', 'PATCH', token=token)
                print(f'Limpeza do agendamento sintético {identificador}: HTTP {status}')
            except Exception:
                print(f'Confira manualmente o agendamento sintético {identificador}.')
    triagem = checar('Pré-triagem sintética', api(base, '/pre-triagens', 'POST', token=a, dados={
        'descricao': 'Dados fictícios para teste de integração: desconforto no joelho',
        'duracao': '2 dias', 'intensidade': 2, 'faixaEtaria': '60 a 74 anos'}), 200, dict,
        ('idPreTriagem', 'especialidades', 'nivelPrioridade', 'resumo', 'origem', 'aviso'))
    exigir(triagem['origem'] in ('IA', 'FALLBACK'), 'Origem da triagem inválida.')
    exigir(isinstance(triagem['especialidades'], list), 'Especialidades devem ser uma lista.')
    exigir(not args.origem_triagem or triagem['origem'] == args.origem_triagem, 'Origem diferente da esperada.')
    print('ID de pré-triagem sintética:', triagem['idPreTriagem'], '| origem:', triagem['origem'])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--url', default='http://localhost:8080')
    parser.add_argument('--autenticado', action='store_true')
    parser.add_argument('--perfis', action='store_true', help='Valida também contas sintéticas PROF e ADMIN em homologação/local.')
    parser.add_argument('--escrita', action='store_true')
    parser.add_argument('--permitir-escrita-remota', action='store_true')
    parser.add_argument('--data')
    parser.add_argument('--disponibilidade-id', type=int)
    parser.add_argument('--origem-triagem', choices=['IA', 'FALLBACK'])
    args = parser.parse_args()
    try:
        validar(args)
    except (AssertionError, RuntimeError, ValueError) as exc:
        print('FALHA:', str(exc), file=sys.stderr)
        return 1
    print('Validações selecionadas concluídas.')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
