-- Gestiva ERP V2
-- V31: integrazione piano dei conti cespiti.
-- Inserimento dei soli conti mancanti.

CREATE TEMPORARY TABLE fa_v31_specs (
    code VARCHAR(30) NOT NULL PRIMARY KEY,
    name VARCHAR(180) NOT NULL,
    account_type VARCHAR(30) NOT NULL,
    nature VARCHAR(30) NOT NULL,
    parent_code VARCHAR(30) NOT NULL
) ENGINE=InnoDB;

INSERT INTO fa_v31_specs
    (code, name, account_type, nature, parent_code)
VALUES
    ('1500', 'Immobilizzazioni materiali', 'ASSET', 'DEBIT', '1000'),
    ('1590', 'Fondo ammortamento immobilizzazioni materiali', 'ASSET', 'CREDIT', '1000'),
    ('4500', 'Plusvalenze da cessione cespiti', 'REVENUE', 'CREDIT', '4000'),
    ('5400', 'Ammortamenti immobilizzazioni materiali', 'COST', 'DEBIT', '5000'),
    ('5500', 'Minusvalenze da dismissione cespiti', 'COST', 'DEBIT', '5000');

CREATE TEMPORARY TABLE fa_v31_scopes (
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    PRIMARY KEY (tenant_id, company_id)
) ENGINE=InnoDB;

INSERT INTO fa_v31_scopes (tenant_id, company_id)
SELECT DISTINCT a.tenant_id, a.company_id
FROM account a
JOIN company c
  ON c.tenant_id = a.tenant_id
 AND c.id = a.company_id
WHERE a.company_id IS NOT NULL;

CREATE TEMPORARY TABLE fa_v31_guard (
    valid_flag INT NOT NULL,
    CHECK (valid_flag = 1)
) ENGINE=InnoDB;

-- Verifica dei conti padre.
INSERT INTO fa_v31_guard (valid_flag)
SELECT CASE WHEN COUNT(*) = 0 THEN 1 ELSE 0 END
FROM fa_v31_scopes s
CROSS JOIN fa_v31_specs d
LEFT JOIN account p
  ON p.tenant_id = s.tenant_id
 AND p.company_id = s.company_id
 AND p.code = d.parent_code
WHERE p.id IS NULL
   OR p.active <> 1
   OR p.leaf_account <> 0
   OR p.level_no <> 1
   OR p.parent_id IS NOT NULL
   OR p.account_type <> d.account_type
   OR p.nature <> CASE
        WHEN d.account_type = 'REVENUE' THEN 'CREDIT'
        ELSE 'DEBIT'
      END;

-- Verifica dei conti esistenti.
INSERT INTO fa_v31_guard (valid_flag)
SELECT CASE WHEN COUNT(*) = 0 THEN 1 ELSE 0 END
FROM fa_v31_scopes s
CROSS JOIN fa_v31_specs d
JOIN account a
  ON a.tenant_id = s.tenant_id
 AND a.company_id = s.company_id
 AND a.code = d.code
JOIN account p
  ON p.tenant_id = s.tenant_id
 AND p.company_id = s.company_id
 AND p.code = d.parent_code
WHERE BINARY a.name <> BINARY d.name
   OR a.account_type <> d.account_type
   OR a.nature <> d.nature
   OR a.active <> 1
   OR a.leaf_account <> 1
   OR a.level_no <> 2
   OR NOT (a.parent_id <=> p.id);

-- Inserimento permanente dei soli conti mancanti.
INSERT INTO account (
    tenant_id, company_id, code, name,
    account_type, nature, parent_id,
    level_no, leaf_account, system_account,
    active, created_at, updated_at
)
SELECT
    s.tenant_id,
    s.company_id,
    d.code,
    d.name,
    d.account_type,
    d.nature,
    p.id,
    2, 1, 1, 1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM fa_v31_scopes s
CROSS JOIN fa_v31_specs d
JOIN account p
  ON p.tenant_id = s.tenant_id
 AND p.company_id = s.company_id
 AND p.code = d.parent_code
LEFT JOIN account existing_account
  ON existing_account.tenant_id = s.tenant_id
 AND existing_account.company_id = s.company_id
 AND existing_account.code = d.code
WHERE existing_account.id IS NULL
ORDER BY s.tenant_id, s.company_id, d.code;

DROP TEMPORARY TABLE fa_v31_guard;
DROP TEMPORARY TABLE fa_v31_scopes;
DROP TEMPORARY TABLE fa_v31_specs;
