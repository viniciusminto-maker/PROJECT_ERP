"""Leitor do banco do Saturno (SQL Server) para as importações do PROJECT_ERP (somente leitura na origem).

ml-7: "bancos" e "cadastro" agora são feitos em Java pela API (dao/imports/SaturnoDAO, mssql-jdbc; contrato em
docs/contrato/import.md) e ficam aqui só como referência. A API ainda chama este script apenas no "exportar" da
criação de base com importação completa (TenantsService), até aquele módulo ser migrado.

  py saturno.py bancos                              -> JSON: bancos do servidor que têm as tabelas do Saturno
  py saturno.py exportar --origem DB --dir PASTA    -> um CSV por tabela + PASTA/manifesto.json (importação completa)
  py saturno.py cadastro --origem DB                -> JSON: empresas, departamentos, centros de custo, cargos,
                                                       horários, funcionários e documentos (importação de cadastro)
Servidor: variável SATURNO_SERVER (padrão localhost), autenticação do Windows. Nada é gravado no SQL Server.

Conexão sempre segura:
  - sempre cifrada (Encrypt). Certificado próprio do SQL Server só é aceito sem conferência NA MESMA MÁQUINA
    (localhost); servidor em outra máquina precisa de certificado válido ou do certificado fixado em SATURNO_CERT
    (arquivo .cer/.pem: Encrypt=strict + ServerCertificate);
  - o nome do servidor é conferido (nada de ';' ou '=' que mude a conexão) e a senha vai escapada;
  - o login precisa ser SÓ DE LEITURA (db_datareader): login que pode gravar ou é sysadmin é recusado
    (SATURNO_PERMITIR_ESCRITA=1 só para teste local).
"""
import csv, datetime, decimal, json, os, re, sys
import pyodbc

SERVER = os.environ.get('SATURNO_SERVER', 'localhost')
RE_DB = re.compile(r'^[A-Za-z0-9_\-]{1,100}$')
# servidor, servidor\instância, servidor,porta (sem ; = { } espaço)
RE_SERVER = re.compile(r'^(tcp:)?[A-Za-z0-9_.\-]{1,253}(\\[A-Za-z0-9_$\-]{1,128})?(,\d{1,5})?$')
LOCAIS = {'localhost', '127.0.0.1', '::1', '(local)', '.'}
# Windows: autenticação do Windows. Linux (servidor Ubuntu): usuário do SQL Server (SATURNO_USER/SATURNO_PASSWORD,
# entregues cifrados pelo systemd à API) e o ODBC Driver 18
USUARIO = os.environ.get('SATURNO_USER', '')
SENHA = os.environ.get('SATURNO_PASSWORD', '')
CERT = os.environ.get('SATURNO_CERT', '')


def erro(msg):
    sys.exit(json.dumps({'ok': False, 'error': msg}))


def local(server):
    host = re.sub(r'^tcp:', '', server).split('\\')[0].split(',')[0].lower()
    return host in LOCAIS


def tls(drv):
    """parâmetros de cifra: fixado (SATURNO_CERT) > local (certificado próprio aceito) > outra máquina (certificado válido)"""
    if CERT:
        if '18' not in drv:
            erro('SATURNO_CERT precisa do ODBC Driver 18')
        if not os.path.isfile(CERT):
            erro('SATURNO_CERT não encontrado: ' + CERT)
        return ';Encrypt=strict;ServerCertificate=' + CERT
    if local(SERVER):
        return ';Encrypt=yes;TrustServerCertificate=yes'
    return ';Encrypt=yes;TrustServerCertificate=no'


def driver():
    d = os.environ.get('SATURNO_DRIVER')
    if d:
        return d
    disp = pyodbc.drivers()
    for nome in ('ODBC Driver 18 for SQL Server', 'ODBC Driver 17 for SQL Server'):
        if nome in disp:
            return nome
    sys.exit(json.dumps({'ok': False, 'error': 'nenhum ODBC Driver 17/18 for SQL Server instalado'}))


def conectar(db='master'):
    if not RE_DB.match(db):
        erro('nome de banco inválido')
    if not RE_SERVER.match(SERVER):
        erro('nome de servidor inválido (use servidor, servidor\\instância ou servidor,porta)')
    if USUARIO and not re.match(r'^[A-Za-z0-9_.\\\-@]{1,128}$', USUARIO):
        erro('usuário do SQL Server inválido')
    drv = driver()
    # senha entre chaves: a } de dentro vira }} (regra do ODBC)
    auth = 'UID=' + USUARIO + ';PWD={' + SENHA.replace('}', '}}') + '}' if USUARIO else 'Trusted_Connection=yes'
    try:
        con = pyodbc.connect(f'DRIVER={{{drv}}};SERVER={SERVER};{auth};DATABASE={db};ApplicationIntent=ReadOnly{tls(drv)}',
                             autocommit=True, timeout=15)
    except pyodbc.Error as e:
        txt = str(e)
        if 'certificate' in txt.lower() or 'certificado' in txt.lower():
            erro('o certificado do SQL Server não é confiável: instale um certificado válido ou fixe-o em SATURNO_CERT')
        raise
    somente_leitura(con)
    return con


def somente_leitura(con):
    """recusa login que pode gravar no banco ou é sysadmin: a leitura do Saturno nunca altera a origem"""
    if os.environ.get('SATURNO_PERMITIR_ESCRITA') == '1':
        return
    c = con.cursor()
    c.execute("SELECT IS_SRVROLEMEMBER('sysadmin'), HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'INSERT'), "
              "HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'UPDATE'), HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'DELETE'), "
              "HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'ALTER')")
    adm, ins, upd, dele, alt = c.fetchone()
    if adm == 1 or 1 in (ins, upd, dele, alt):
        con.close()
        erro('o login do SQL Server pode gravar (ou é sysadmin): use um login só de leitura (db_datareader), '
             'como o projecterp_migracao criado pelo projecterp-simulacao-sql.sh')


def valor_json(v):
    if isinstance(v, (datetime.datetime, datetime.date)):
        return v.isoformat(sep=' ') if isinstance(v, datetime.datetime) else v.isoformat()
    if isinstance(v, decimal.Decimal):
        return float(v)
    if isinstance(v, (bytes, bytearray)):
        return None
    return v


def valor_csv(v, ty):
    if v is None:
        return '\\N'
    if ty == 'bit':
        return 't' if v else 'f'
    if isinstance(v, (bytes, bytearray)):
        return '\\x' + bytes(v).hex()
    if isinstance(v, datetime.datetime):
        return v.isoformat(sep=' ', timespec='milliseconds')
    if isinstance(v, str):
        return v.replace('\x00', '')
    if isinstance(v, decimal.Decimal):
        return format(v, 'f')
    return str(v)


def bancos():
    cn = conectar(); cur = cn.cursor()
    cur.execute("SELECT name FROM sys.databases WHERE database_id > 4 AND state = 0 ORDER BY name")
    out = []
    for (nome,) in cur.fetchall():
        try:
            c2 = conectar(nome).cursor()
            c2.execute("SELECT (SELECT COUNT(*) FROM sys.tables WHERE name LIKE 'HS[_]TB[_]%'), "
                       "(SELECT COUNT(*) FROM dbo.HS_TB_01170 WHERE ISNULL(CK_EXCL_01170,0)=0)")
            tabs, pessoas = c2.fetchone()
            if tabs >= 50:
                out.append({'nome': nome, 'tabelas': tabs, 'funcionarios': pessoas})
        except Exception:
            pass
    print(json.dumps({'ok': True, 'bancos': out}))


def exportar(origem, pasta, colunas_destino=None):
    """colunas_destino: JSON {tabela: [colunas]} da base de destino; exporta só tabelas/colunas que existem nos dois lados,
    na ordem do destino (o \\copy do PostgreSQL recebe exatamente essas colunas)."""
    os.makedirs(pasta, exist_ok=True)
    destino = json.load(open(colunas_destino, encoding='utf-8')) if colunas_destino else None
    cur = conectar(origem).cursor()
    cur.execute("""SELECT t.name, c.name, ty.name FROM sys.tables t JOIN sys.columns c ON c.object_id = t.object_id
        JOIN sys.types ty ON ty.user_type_id = c.user_type_id WHERE t.is_ms_shipped = 0 AND SCHEMA_NAME(t.schema_id) = 'dbo'
        ORDER BY t.name, c.column_id""")
    tabelas = {}
    for t, c, ty in cur.fetchall():
        tabelas.setdefault(t, []).append((c, ty))
    if destino is not None:
        filtradas = {}
        for t, cols in tabelas.items():
            alvo = destino.get(t.lower())
            if not alvo:
                continue
            por_nome = {c.lower(): (c, ty) for c, ty in cols}
            comuns = [por_nome[c] for c in alvo if c in por_nome]
            if comuns:
                filtradas[t] = comuns
        tabelas = filtradas
    manifesto = []
    for t, cols in tabelas.items():
        arq = os.path.join(pasta, t.lower() + '.csv')
        n = 0
        cur.execute('SELECT ' + ', '.join(f'[{c}]' for c, _ in cols) + f' FROM [dbo].[{t}]')
        with open(arq, 'w', encoding='utf-8', newline='') as f:
            w = csv.writer(f, quoting=csv.QUOTE_MINIMAL)
            while True:
                lote = cur.fetchmany(20000)
                if not lote:
                    break
                for r in lote:
                    w.writerow([valor_csv(v, ty) for v, (_, ty) in zip(r, cols)])
                    n += 1
        manifesto.append({'tabela': t.lower(), 'colunas': [c.lower() for c, _ in cols], 'linhas': n, 'arquivo': arq})
        print(json.dumps({'progresso': f'{t}: {n} linha(s)'}), flush=True)
    json.dump(manifesto, open(os.path.join(pasta, 'manifesto.json'), 'w', encoding='utf-8'))
    print(json.dumps({'ok': True, 'tabelas': len(manifesto), 'linhas': sum(m['linhas'] for m in manifesto)}), flush=True)


def cadastro(origem):
    cur = conectar(origem).cursor()

    def tabela(sql):
        cur.execute(sql)
        nomes = [d[0].lower() for d in cur.description]
        return [{k: valor_json(v) for k, v in zip(nomes, r)} for r in cur.fetchall()]

    out = {
        'ok': True,
        'empresas': tabela("SELECT * FROM dbo.HS_TB_01050 WHERE ISNULL(CK_EXC_TB_01050,0) = 0"),
        'departamentos': tabela("SELECT * FROM dbo.HS_TB_01060 WHERE ISNULL(CK_EXCL_TB_01060,0) = 0"),
        'centros': tabela("SELECT * FROM dbo.HS_TB_01150 WHERE ISNULL(CK_EXCL_01150,0) = 0"),
        'cargos': tabela("SELECT * FROM dbo.HS_TB_01160 WHERE ISNULL(CK_EXCL_01160,0) = 0"),
        'horarios': tabela("SELECT * FROM dbo.HS_TB_01140 WHERE ISNULL(CK_EXCLUIDO,0) = 0"),
        'pessoas': tabela("SELECT * FROM dbo.HS_TB_01170 WHERE ISNULL(CK_EXCL_01170,0) = 0"),
        'documentos': tabela("SELECT d.* FROM dbo.HS_TB_01175 d JOIN dbo.HS_TB_01170 p ON p.PK_ID_HS_TB_01170 = d.FK_ID_TB_01170 WHERE ISNULL(p.CK_EXCL_01170,0) = 0"),
    }
    sys.stdout.write(json.dumps(out, ensure_ascii=False))


if __name__ == '__main__':
    a = sys.argv[1:]
    arg = lambda n: a[a.index(n) + 1] if n in a else None
    try:
        if a and a[0] == 'bancos':
            bancos()
        elif a and a[0] == 'exportar':
            exportar(arg('--origem'), arg('--dir'), arg('--colunas'))
        elif a and a[0] == 'cadastro':
            cadastro(arg('--origem'))
        else:
            sys.exit(__doc__)
    except pyodbc.Error as e:
        print(json.dumps({'ok': False, 'error': 'SQL Server: ' + str(e).split('] ')[-1][:300]}))
        sys.exit(2)
