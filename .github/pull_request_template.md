## O que muda

<!-- uma ou duas frases; card do Jira ML-NN -->
Jira: ML-

## Tipo

- [ ] feat (funcionalidade)  - [ ] fix (correção)  - [ ] refactor  - [ ] docs  - [ ] chore/ci  - [ ] segurança

## Conferência (padrão de engenharia Acme v4)

- [ ] `npm test` passou (cópia anonimizada; nunca dado real) — anexe o resumo do `tools/teste/ultimo-resultado.txt`
- [ ] HTTP em `controllers`, regra em `services`, SQL em `dao`, nomes de código em inglês (o `ArchitectureTest` confere)
- [ ] Mudança no banco = migração nova em `java-api/src/main/resources/db/` (nunca editar uma já publicada)
- [ ] Rota nova: entrou na matriz rota × perfil (`tools/teste/casos/14-matriz-rotas.js`) e no `java-api/src/test/resources/openapi.yaml`
- [ ] Multiempresa/multicliente: testado com usuário de outra empresa e outra base (positivo e negativo)
- [ ] Dado pessoal ou sensível (rosto, CPF, saúde, GPS): conferido com o ROPA/RIPD (`docs/lgpd`) e sem descarte durante o contrato
- [ ] Sem segredo no código, log ou teste; nada de "Matrícula" (é **Folha**)
- [ ] App mudou: `versionCode`/`versionName` aumentados
- [ ] Decisão de arquitetura, segurança ou dado: ADR em `docs/conformidade`

## Como foi testado

<!-- passos e evidência -->

## Risco e volta atrás

<!-- o que pode dar errado e como desfazer (jar anterior, migração compensatória, flag) -->
