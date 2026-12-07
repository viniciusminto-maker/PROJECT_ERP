'use strict';

const PG_BASE = {
    host: process.env.PG_HOST || '127.0.0.1',
    port: parseInt(process.env.PG_PORT || '5432', 10),
    user: process.env.PG_USER || 'postgres',
    password: process.env.PG_PASSWORD || '',
    max: 10,
    idleTimeoutMillis: 30000,
    connectionTimeoutMillis: 10000,
};

const TENANTS = {
    acme: {
        label: 'Acme',
        ...PG_BASE,
        database: process.env.PG_DB_ACME || 'project_erp',
        schema:   process.env.PG_SCHEMA_ACME || 'project_erp_new',
    },
    empresa2: {
        label: 'Empresa 2',
        ...PG_BASE,
        database: process.env.PG_DB_EMPRESA2 || 'project_erp_2',
        schema:   process.env.PG_SCHEMA_EMPRESA2 || 'project_erp_new',
    },
};

const MASTER = {
    ...PG_BASE,
    database: process.env.PG_DB_MASTER || 'project_erp',
    schema:   process.env.PG_SCHEMA_MASTER || 'project_erp_new',
};

const ACCESS_TTL_MS  = 24 * 60 * 60 * 1000;
const REFRESH_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const CLEANUP_MS     = 60 * 60 * 1000;

module.exports = { TENANTS, MASTER, ACCESS_TTL_MS, REFRESH_TTL_MS, CLEANUP_MS };