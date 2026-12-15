CREATE TABLE IF NOT EXISTS accounting_period (
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    month_start DATE NOT NULL,
    closed BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (tenant_id, company_id, month_start),
    CONSTRAINT fk_accounting_period_company FOREIGN KEY (tenant_id, company_id) REFERENCES company (tenant_id, id),
    CONSTRAINT chk_accounting_period_month CHECK (DAYOFMONTH(month_start) = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS accounting_period_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    month_start DATE NOT NULL,
    closed BOOLEAN NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_accounting_period_event_month (tenant_id, company_id, month_start, id),
    CONSTRAINT fk_accounting_period_event_month FOREIGN KEY (tenant_id, company_id, month_start)
        REFERENCES accounting_period (tenant_id, company_id, month_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
