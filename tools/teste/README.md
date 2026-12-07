# Testes automáticos

Rode sempre que mexer no sistema, antes de publicar:

```bash
npm test
```

O que acontece, nesta ordem:

1. **Java:** formatação, testes de unidade e o jar (`mvnw spotless:check test package`, JDK 25).
2. **Conversor do Saturno** (`teste_saturno.py`): sem banco. Um driver falso confere a string de conexão.
3. **Ambiente:** cria `projecterp_teste_auto`, uma **cópia anonimizada** do banco local (`tools/anonimizar-copia.sql`). Se sobrar algum nome real, o teste para. Depois sobe a API nessa cópia, na porta **3299**.
4. **Casos** (`casos/*.js`), em ordem:
   - `01-seguranca`: sem token, token na URL, cabeçalhos, ETag SHA-256, trilhas de auditoria que não aceitam alteração.
   - `02-autorizacao`: usuário restrito a uma empresa, usuário comum × master, aparelho (QR) só nas rotas do app, troca de base.
   - `03-concorrencia`: 12 batidas ao mesmo tempo → NSR do CNPJ único e sem lacuna; batida repetida não duplica.
   - `04-horas`: cálculo de horas com o **resultado esperado escrito** (jornada, atraso, extra, marcação ímpar, fora de ordem, excluída, abono, falta, virada, período).
   - `05-cadastros`: hora-aula e professor, manutenção geral e o log de alterações (só o que mudou).
   - `06-bases-acesso`: cancelar (só tira do ar) e ativar com documento, política de senha, reativar usuário e aparelho.
   - `07-epi-fiscal-feriados`: relatórios e exportação de estoque, AFD do REP-P (NSR 1..n), AEJ, feriados (só sugere).
   - `tools/teste-senhas.js`: senhas Argon2id, MFA, NR-1 e token.
5. **No fim**, mesmo se der erro: para a API e **apaga a cópia**. O status aparece na tela e fica em `tools/teste/ultimo-resultado.txt`. O código de saída é 1 se algo falhou.

Opções:

```bash
npm test -- --rapido       # sem o Maven (usa o jar já gerado em java-api/target)
npm test -- --so=horas     # só os casos cujo arquivo tem "horas"
npm test -- --manter       # não apaga a cópia no fim (para investigar)
npm test -- --so=01-,14-   # vários trechos separados por vírgula
npm test -- --sintetico    # banco SINTÉTICO (schema do repositório + tools/teste/sintetico.sql), sem copiar o banco local
```

**Banco sintético (CI, revisão N18):** monta o banco a partir de `migracao/pg` (compatibilidade, tabelas, chaves e as 155
rotinas) e de `tools/teste/sintetico.sql` (2 empresas, 18 colaboradores com CPF gerado, horário, parâmetro, eventos e
motivos, tudo fictício). É o que o job `api` do GitHub roda, com um PostgreSQL descartável.

O que precisa na máquina: o PostgreSQL local com o banco do `.env`, o Node, o JDK 21 e, para o Saturno, o Python 3.
O banco de verdade nunca é usado nos testes: o nome da cópia é fixo e é conferido antes de qualquer coisa.

**Novo caso:** crie `casos/NN-nome.js` exportando `{ nome, async rodar(t) { ... } }`. O `t` oferece:
- `t.api(método, rota, corpo, { token })`: devolve `{ s, j, buf, h }`;
- `t.db`: pool na cópia;
- `t.ok(condição, mensagem, detalhe)`;
- `t.esperar(ms)`.
