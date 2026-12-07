// Configurações › Planilhas: modelo e exportação de todos os cadastros; importar cria, altera e aponta o erro por linha
// Contrato novo (docs/contrato/spreadsheets.md): chaves e campos em inglês, erro { status, message, code }.
'use strict';
module.exports = {
  nome: 'Planilhas de cadastro (modelo, exportar, importar)',
  async rodar(t) {
    let r = await t.api('GET', '/api/spreadsheets');
    const cads = Array.isArray(r.j) ? r.j : [];
    t.ok(r.s === 200 && cads.length >= 20 && ['companies', 'persons', 'schedules', 'rosters', 'events', 'ppeMaterials', 'calendars'].every(c => cads.some(x => x.key === c)), 'lista de cadastros', cads.map(x => x.key));

    // modelo e exportação de todos (xlsx = zip, começa com PK)
    const ruins = [];
    for (const c of cads) {
      for (const tipo of c.imports ? ['template', 'export'] : ['export']) {
        const ini = Date.now();
        const x = await t.api('GET', `/api/spreadsheets/${c.key}/${tipo}`);
        if (x.s !== 200 || !x.buf || x.buf.slice(0, 2).toString() !== 'PK') ruins.push(`${c.key}/${tipo}: ${x.s} ${x.j?.message || ''}`);
        if (Date.now() - ini > 120000) ruins.push(`${c.key}/${tipo}: lento (${Math.round((Date.now() - ini) / 1000)} s)`);
      }
    }
    t.ok(!ruins.length, 'planilha modelo e exportação de todos os cadastros', ruins);

    const b64 = s => Buffer.from('﻿' + s, 'utf8').toString('base64');
    const imp = (chave, file, checkOnly) => t.api('POST', `/api/spreadsheets/${chave}/import`, { file, checkOnly });
    const erros = j => j.message || (j.rows || []).filter(l => l.action === 'error');

    // ida e volta: exportar as empresas e importar a mesma planilha = só alterações, sem erro
    const exp = await t.api('GET', '/api/spreadsheets/companies/export');
    r = await imp('companies', exp.buf.toString('base64'), true);
    t.ok(r.s === 200 && r.j.checkOnly === true && r.j.created === 0 && r.j.errors === 0 && r.j.updated > 0, 'empresas exportadas conferem como alteração', erros(r.j));
    r = await imp('companies', exp.buf.toString('base64'), false);
    t.ok(r.s === 200 && r.j.errors === 0, 'empresas exportadas importam de volta sem erro', erros(r.j));

    // tabela de apoio por CSV: cria; de novo não duplica
    r = await imp('departments', b64('Código;Descrição\n9901;DEPTO PLANILHA\n'), true);
    t.ok(r.s === 200 && r.j.created === 1, 'conferir mostra o que vai criar', r.j);
    r = await imp('departments', b64('Código;Descrição\n9901;DEPTO PLANILHA\n'), false);
    const lk = (await t.api('GET', '/api/lookups')).j;
    t.ok(r.j.created === 1 && lk.departments.some(d => String(d.code) === '9901'), 'departamento criado pela planilha', r.j);
    r = await imp('departments', b64('Código;Descrição\n9901;DEPTO PLANILHA\n'), false);
    t.ok(r.j.created === 0 && r.j.rows[0].action === 'unchanged' && /já cadastrado/.test(r.j.rows[0].message), 'importar de novo não duplica', r.j.rows);

    // material do EPI: cria e depois altera pela chave (Código)
    r = await imp('ppeMaterials', b64('Código;Descrição;Tipo;Valor unitário\nPLAN01;LUVA PLANILHA;EPI;12,50\n'), false);
    t.ok(r.j.created === 1, 'material criado', r.j.rows);
    r = await imp('ppeMaterials', b64('Código;Descrição;Valor unitário\nPLAN01;LUVA PLANILHA DOIS;13\n'), false);
    const mat = (await t.db.query("SELECT descricao, valor_unit, tipo FROM epi_material_api WHERE codigo = 'PLAN01'")).rows[0];
    t.ok(r.j.updated === 1 && mat.descricao === 'LUVA PLANILHA DOIS' && Number(mat.valor_unit) === 13 && mat.tipo === 'EPI', 'material alterado mantendo o que não veio', [r.j.rows, mat]);

    // horário com as marcações da semana e escala que usa ele
    r = await imp('schedules', b64('Código;Descrição;Tipo;Dom tipo;Seg entrada;Seg saída refeição;Seg volta refeição;Seg saída;Sáb tipo\n9901;PLANILHA 08-17;Jornada;DSR;08:00;12:00;13:00;17:00;Livre\n'), false);
    // cadastros no contrato novo (docs/contrato/registrations.md)
    const hid = (await t.api('GET', '/api/registrations/schedules')).j.find(h => String(h.code) === '9901')?.id;
    const hd = hid ? (await t.api('GET', '/api/registrations/schedules/' + hid)).j : null;
    t.ok(r.j.created === 1 && hd && hd.days[0].type === 'weeklyRest' && hd.days[1].start === '08:00' && hd.days[1].end === '17:00', 'horário criado com os dias da planilha', [r.j.rows, hd && hd.days.slice(0, 2)]);
    r = await imp('rosters', b64('Código;Descrição;Início do ciclo;Sequência\n9901;PLANILHA 12X36;01/01/2026;T9901 F\n'), false);
    t.ok(r.j.created === 1, 'escala criada com a sequência T + horário', r.j.rows);

    // pessoa: cria pelo crachá com os códigos dos cadastros ligados; depois altera só o nome
    // (listas do cadastro da pessoa no contrato novo: companies, departments... com "code", docs/contrato/persons.md)
    const um = k => (lk[k] || [])[0]?.code;
    const p = { emp: um('companies'), dep: um('departments'), cc: um('costCenters'), cargo: um('jobTitles'), hor: um('schedules'), par: um('parameters') };
    if (Object.values(p).some(v => v == null)) return t.ok(false, 'a cópia precisa de empresa, departamento, centro, cargo, horário e parâmetro', p);
    const cab = 'Crachá;Nome;Admissão;Empresa (código);Departamento (código);Centro de custo (código);Cargo (código);Horário (código);Parâmetro (código);Tipo';
    r = await imp('persons', b64(`${cab}\n990001;PESSOA DA PLANILHA;01/02/2026;${p.emp};${p.dep};${p.cc};${p.cargo};${p.hor};${p.par};Horista\n990002;SEM ADMISSAO;;${p.emp};${p.dep};${p.cc};${p.cargo};${p.hor};${p.par};\n`), false);
    let pes = (await t.db.query("SELECT ds_nome_hs_tb_01170 AS nome FROM hs_tb_01170 WHERE nm_codch_hs_tb_01170::text = '990001'")).rows[0];
    t.ok(r.j.created === 1 && r.j.errors === 1 && pes && pes.nome === 'PESSOA DA PLANILHA' && /Admiss/.test(r.j.rows[1].message || ''), 'pessoa criada e a linha sem admissão aponta o erro', r.j.rows);
    r = await imp('persons', b64('Crachá;Nome\n990001;PESSOA RENOMEADA\n'), false);
    pes = (await t.db.query("SELECT ds_nome_hs_tb_01170 AS nome FROM hs_tb_01170 WHERE nm_codch_hs_tb_01170::text = '990001'")).rows[0];
    t.ok(r.j.updated === 1 && pes.nome === 'PESSOA RENOMEADA', 'pessoa alterada só no que veio preenchido', r.j.rows);

    r = await imp('companies', b64('Nada;Errado\n1;2\n'), true);
    t.ok(r.s === 400 && /títulos/.test(r.j.message || ''), 'planilha de outro cadastro é recusada', r.j.message);
    r = await imp('ppeReasons', b64('Código\n1\n'), true);
    t.ok(r.s === 400, 'cadastro só de exportação não importa', r.j.message);
  },
};
