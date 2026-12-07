"""Testes do conversor do Saturno (importacao/saturno.py) SEM banco: um pyodbc falso registra a string de conexão.
Confere: servidor validado, senha escapada, cifra sempre ligada, certificado só local ou fixado, login com escrita recusado.
Rode: py -I tools/teste/teste_saturno.py   (sai com 1 se algo falhar)"""
import importlib, json, os, sys, types

RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
try:
    sys.stdout.reconfigure(encoding='utf-8')   # console do Windows (cp1252) não tem ✔/✘
except Exception:
    pass
falhas, oks = [], 0


def ok(cond, msg):
    global oks
    if cond:
        oks += 1
        print('✔ ' + msg)
    else:
        falhas.append(msg)
        print('✘ ' + msg)


class Cursor:
    def __init__(self, perms): self.perms = perms
    def execute(self, sql): pass
    def fetchone(self): return self.perms


class Conexao:
    def __init__(self, perms): self.perms, self.fechada = perms, False
    def cursor(self): return Cursor(self.perms)
    def close(self): self.fechada = True


def carregar(env, perms=(0, 0, 0, 0, 0)):
    """importa o saturno.py de novo com o ambiente e o pyodbc falso; devolve (módulo, chamadas)"""
    chamadas = []
    falso = types.ModuleType('pyodbc')
    falso.Error = Exception
    falso.drivers = lambda: ['ODBC Driver 18 for SQL Server']
    falso.connect = lambda s, **k: chamadas.append(s) or Conexao(perms)
    sys.modules['pyodbc'] = falso
    for k in ('SATURNO_SERVER', 'SATURNO_USER', 'SATURNO_PASSWORD', 'SATURNO_CERT', 'SATURNO_PERMITIR_ESCRITA', 'SATURNO_DRIVER'):
        os.environ.pop(k, None)
    os.environ.update(env)
    sys.path.insert(0, os.path.join(RAIZ, 'importacao'))
    sys.modules.pop('saturno', None)
    return importlib.import_module('saturno'), chamadas


def recusa(env, perms=(0, 0, 0, 0, 0)):
    m, ch = carregar(env, perms)
    try:
        m.conectar('BANCO')
    except SystemExit as e:
        return json.loads(str(e.code)).get('error', ''), ch
    return None, ch


# servidor validado (nada de ; = { } ou espaço que mude a conexão)
for s in ['localhost', 'srv\\SQLEXPRESS', '10.0.0.5,1433', 'tcp:srv,1433']:
    erro, ch = recusa({'SATURNO_SERVER': s})
    ok(erro is None and len(ch) == 1, f'servidor aceito: {s}')
for s in ['x;UID=sa', 'a b', 'srv;Trusted_Connection=yes', 'srv}']:
    erro, ch = recusa({'SATURNO_SERVER': s})
    ok(erro and 'servidor' in erro and not ch, f'servidor recusado: {s!r}')

# senha com } é escapada (}} dentro das chaves)
_, ch = recusa({'SATURNO_SERVER': 'localhost', 'SATURNO_USER': 'projecterp_migracao', 'SATURNO_PASSWORD': 'a}b;c'})
ok(ch and 'PWD={a}}b;c}' in ch[0], 'senha escapada na conexão')

# cifra: local aceita certificado próprio; outra máquina exige certificado válido; SATURNO_CERT fixa
_, ch = recusa({'SATURNO_SERVER': 'localhost'})
ok('Encrypt=yes' in ch[0] and 'TrustServerCertificate=yes' in ch[0], 'local: cifrado, certificado próprio aceito')
_, ch = recusa({'SATURNO_SERVER': '10.0.0.5'})
ok('Encrypt=yes' in ch[0] and 'TrustServerCertificate=no' in ch[0], 'outra máquina: cifrado e certificado conferido')
cert = os.path.join(RAIZ, 'tools', 'teste', 'teste_saturno.py')   # qualquer arquivo existente serve para o teste
_, ch = recusa({'SATURNO_SERVER': '10.0.0.5', 'SATURNO_CERT': cert})
ok('Encrypt=strict' in ch[0] and 'ServerCertificate=' in ch[0], 'certificado fixado (SATURNO_CERT): Encrypt=strict')
erro, _ = recusa({'SATURNO_SERVER': '10.0.0.5', 'SATURNO_CERT': 'Z:/nao/existe.cer'})
ok(erro and 'SATURNO_CERT' in erro, 'certificado fixado que não existe é recusado')

# login só de leitura: sysadmin ou com INSERT/UPDATE/DELETE/ALTER é recusado
erro, _ = recusa({'SATURNO_SERVER': 'localhost'}, perms=(1, 0, 0, 0, 0))
ok(erro and 'leitura' in erro, 'login sysadmin recusado')
erro, _ = recusa({'SATURNO_SERVER': 'localhost'}, perms=(0, 1, 0, 0, 0))
ok(erro and 'leitura' in erro, 'login com permissão de gravar recusado')
erro, _ = recusa({'SATURNO_SERVER': 'localhost'}, perms=(0, 0, 0, 0, 0))
ok(erro is None, 'login só de leitura aceito')
erro, _ = recusa({'SATURNO_SERVER': 'localhost'}, perms=('x', 0, 0, 0, 0))
ok(erro is None or 'leitura' in erro, 'resposta estranha do servidor não derruba')

# nome de banco validado
m, _ = carregar({'SATURNO_SERVER': 'localhost'})
try:
    m.conectar('banco; DROP')
    ok(False, 'nome de banco inválido recusado')
except SystemExit:
    ok(True, 'nome de banco inválido recusado')

print(f'saturno: {oks} ok, {len(falhas)} falha(s)')
sys.exit(1 if falhas else 0)
