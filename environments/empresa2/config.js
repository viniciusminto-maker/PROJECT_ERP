// Endereço da API:
//  - aberto pelas portas 8080/8081 (rede local): API no mesmo IP/nome, porta 3000;
//  - aberto pela própria API ou por endereço externo (túnel HTTPS): API no MESMO endereço da página.
window.APP_CONFIG = {
  API_BASE: /^(8080|8081)$/.test(location.port) ? location.protocol + "//" + location.hostname + ":3000" : location.origin,
  TENANT_HINT: "empresa2",
  NOME_EMPRESA: "Empresa 2",
  TENANTS: [
    { id: "acme", label: "Acme" },
    { id: "empresa2", label: "Empresa 2" }
  ]
};