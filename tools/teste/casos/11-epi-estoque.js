// EPI: na entrega o estoque de onde sai é escolhido (inclusive na requisição pendente) e cada material traz o saldo por estoque
// ml-7: contrato novo (docs/contrato/ppe.md): campos em inglês, 201 na criação, 422 regra, 403 senha
'use strict';
module.exports = {
  nome: 'EPI: escolher o estoque na entrega',
  async rodar(t) {
    const mat = (await t.db.query('SELECT id FROM epi_material_api WHERE ativo AND controla_estoque ORDER BY id LIMIT 1').catch(() => ({ rows: [] }))).rows[0];
    const pk = (await t.db.query(`SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND COALESCE(ck_desl_01170,false) = false ORDER BY pk_id_hs_tb_01170 LIMIT 1`)).rows[0]?.pk;
    if (!mat || !pk) return t.ok(false, 'a cópia precisa de um material com estoque e um colaborador');
    let r = await t.api('POST', '/api/ppe/warehouse', { code: 'T2', description: 'Estoque teste 2' });
    t.ok(r.s === 200, 'segundo almoxarifado', r.j);
    r = await t.api('POST', '/api/ppe/stock/entry', { warehouse: 'T2', items: [{ materialId: mat.id, quantity: 5 }], notes: 'teste' });
    t.ok(r.s === 200, 'entrada no estoque T2', r.j);
    r = await t.api('GET', '/api/ppe/materials');
    const m = (Array.isArray(r.j) ? r.j : []).find(x => x.id === mat.id);
    t.ok(m && m.stockByWarehouse && Number(m.stockByWarehouse.T2) >= 5, 'material traz o saldo de cada estoque', m && m.stockByWarehouse);

    // requisição pendente (como a do app: nasce no estoque 1) entregue escolhendo o T2
    r = await t.api('POST', '/api/ppe/movements', { type: 'DELIVERY', personId: pk, warehouse: '1', items: [{ materialId: mat.id, quantity: 2 }] });
    const id = r.j.id;
    t.ok(r.s === 201 && id, 'requisição pendente criada (201)', r.j);
    const antes = Number((await t.db.query("SELECT quantidade FROM epi_estoque_api WHERE almox = 'T2' AND material_id = $1", [mat.id])).rows[0].quantidade);
    r = await t.api('POST', `/api/ppe/movements/${id}/complete`, { warehouse: 'NAOEXISTE', photo: 'data:image/jpeg;base64,' + Buffer.alloc(3000, 1).toString('base64') });
    let mov = (await t.db.query('SELECT almox, status FROM epi_mov_api WHERE id = $1', [id])).rows[0];
    t.ok(r.s === 422 && mov.almox === '1' && mov.status === 'PENDENTE', 'estoque inválido é recusado (422) e nada muda', [r.s, r.j.message, mov]);
    r = await t.api('POST', `/api/ppe/movements/${id}/complete`, { warehouse: 'T2', mode: 'password', password: 'senha-errada' });
    mov = (await t.db.query('SELECT almox, status FROM epi_mov_api WHERE id = $1', [id])).rows[0];
    t.ok(r.s === 403 && mov.almox === '1' && mov.status === 'PENDENTE', 'confirmação recusada não troca o estoque', [r.s, r.j.message, mov]);
    r = await t.api('POST', `/api/ppe/movements/${id}/complete`, { warehouse: 'T2', photo: 'data:image/jpeg;base64,' + Buffer.alloc(3000, 1).toString('base64') });
    mov = (await t.db.query('SELECT almox, status FROM epi_mov_api WHERE id = $1', [id])).rows[0];
    const depois = Number((await t.db.query("SELECT quantidade FROM epi_estoque_api WHERE almox = 'T2' AND material_id = $1", [mat.id])).rows[0].quantidade);
    t.ok(r.s === 200 && mov.almox === 'T2' && mov.status === 'CONCLUIDO' && depois === antes - 2, 'entrega sai do estoque escolhido na hora', [r.s, r.j.message, mov, antes, depois]);
  },
};
