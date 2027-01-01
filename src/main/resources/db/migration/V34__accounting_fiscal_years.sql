CREATE TABLE accounting_fiscal_year (
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    fiscal_year SMALLINT UNSIGNED NOT NULL,
    state VARCHAR(10) NOT NULL DEFAULT 'OPEN',
    state_version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (tenant_id, company_id, fiscal_year),

    CONSTRAINT fk_afy_company
        FOREIGN KEY (tenant_id, company_id)
        REFERENCES company (tenant_id, id),

    CONSTRAINT chk_afy_year
        CHECK (fiscal_year BETWEEN 1000 AND 9999),

    CONSTRAINT chk_afy_state
        CHECK (CAST(state AS BINARY) IN ('OPEN', 'CLOSED')),

    CONSTRAINT chk_afy_initial_version
        CHECK (state_version > 0 OR CAST(state AS BINARY) = 'OPEN')

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


CREATE TABLE accounting_fiscal_year_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    fiscal_year SMALLINT UNSIGNED NOT NULL,

    event_type VARCHAR(12) NOT NULL,
    previous_state VARCHAR(10) NULL,
    new_state VARCHAR(10) NOT NULL,
    state_version BIGINT UNSIGNED NOT NULL,

    actor_user_id BIGINT NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    reason VARCHAR(500) NOT NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_afye_version (
        tenant_id,
        company_id,
        fiscal_year,
        state_version
    ),

    CONSTRAINT fk_afye_year
        FOREIGN KEY (tenant_id, company_id, fiscal_year)
        REFERENCES accounting_fiscal_year (
            tenant_id, company_id, fiscal_year
        ),

    CONSTRAINT chk_afye_actor
        CHECK (
            actor_user_id > 0
            AND CHAR_LENGTH(TRIM(actor_name)) > 0
        ),

    CONSTRAINT chk_afye_reason
        CHECK (CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500),

    CONSTRAINT chk_afye_transition
        CHECK (
            (
                CAST(event_type AS BINARY) = 'CREATED'
                AND previous_state IS NULL
                AND CAST(new_state AS BINARY) = 'OPEN'
                AND state_version = 0
            )
            OR
            (
                CAST(event_type AS BINARY) = 'CLOSED'
                AND previous_state IS NOT NULL
                AND CAST(previous_state AS BINARY) = 'OPEN'
                AND CAST(new_state AS BINARY) = 'CLOSED'
                AND state_version > 0
            )
            OR
            (
                CAST(event_type AS BINARY) = 'REOPENED'
                AND previous_state IS NOT NULL
                AND CAST(previous_state AS BINARY) = 'CLOSED'
                AND CAST(new_state AS BINARY) = 'OPEN'
                AND state_version > 0
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
