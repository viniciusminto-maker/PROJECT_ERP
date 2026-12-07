# Segurança — PROJECT_ERP

## Como avisar uma vulnerabilidade

**Não abra issue pública.** Use o aviso privado do GitHub (Security › Report a vulnerability) ou o canal do encarregado
(DPO) indicado em docs/lgpd/ENCARREGADO_DPO.md. Diga o que encontrou, como reproduzir e o
impacto. Não teste com dado real de colaborador e não copie dado pessoal para fora.

| Gravidade | Primeira resposta | Correção |
|---|---|---|
| Crítica (acesso a dado de outro cliente/empresa, rosto, CPF, saúde, execução remota) | 24 h | o quanto antes, com publicação fora de hora se preciso |
| Alta | 3 dias úteis | próxima publicação |
| Média/baixa | 10 dias úteis | planejada no Jira (projeto ML) |

Incidente com dado pessoal segue o runbook de incidente (LGPD art. 48).

## O que já está em vigor

- Sessão do painel em cookie HttpOnly + anti-CSRF; CSP estrita; tokens só pelo hash no banco; MFA do master.
- Um papel de banco por cliente; trilhas de auditoria só INSERT; master em schema próprio.
- HTTPS em todo caminho (Tailscale Funnel fora, certificado da casa dentro); administração só na tailnet.
- Segredos cifrados (systemd-creds); backups cifrados (age) com teste de restauração mensal.
- CI: gitleaks, CodeQL (manual), SBOM CycloneDX, OSV, Dependabot; matriz rota × perfil; teste de arquitetura.

Detalhes: docs/conformidade/adocao-v4 e [docs/MANUTENCAO.md](docs/MANUTENCAO.md).
