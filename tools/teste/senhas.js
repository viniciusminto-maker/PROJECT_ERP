'use strict';
// Senhas usadas pelos testes automáticos. Nenhuma fica gravada no código:
// cada execução gera senhas novas, a não ser que sejam informadas por variável de ambiente
// (TESTE_SENHA_MASTER, TESTE_SENHA_1, TESTE_SENHA_2), como em .env.example.
const crypto = require('crypto');
const gerada = () => 'Tst#' + crypto.randomBytes(8).toString('hex') + '9';
module.exports = {
  SENHA_MASTER: process.env.TESTE_SENHA_MASTER || gerada(),
  SENHA_1: process.env.TESTE_SENHA_1 || gerada(),
  SENHA_2: process.env.TESTE_SENHA_2 || gerada(),
};
