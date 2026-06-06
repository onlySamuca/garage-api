-- DROP TABLE IF EXISTS
DROP TABLE IF EXISTS daas_garage_vehicle CASCADE;

-- CREATE TABLES AND INDEXES

CREATE TABLE daas_garage_vehicle (
    id                              VARCHAR(36) NOT NULL,
    status                          VARCHAR(16) NOT NULL,
    type                            VARCHAR(36) NOT NULL,
    created_at                      TIMESTAMP NOT NULL,
    created_by_application_id       VARCHAR(36) NOT NULL,
    created_by_user_id              VARCHAR(36) NULL,
    created_with_token_id           VARCHAR(36) NULL,
    last_modified_at                TIMESTAMP NULL,
    last_modified_by_application_id VARCHAR(36) NULL,
    last_modified_by_user_id        VARCHAR(36) NULL,
    last_modified_with_token_id     VARCHAR(36) NULL,
    -- business columns constraints
    CONSTRAINT daas_garage_vehicle_pk PRIMARY KEY ( id ),
    CONSTRAINT daas_garage_vehicle_ck_domain_status CHECK ( status IN ( 'active', 'inactive' ) ),
    -- meta columns constraints
    CONSTRAINT daas_garage_vehicle_fk_created_by_application FOREIGN KEY ( created_by_application_id ) REFERENCES daas_iam_application ( id ),
    CONSTRAINT daas_garage_vehicle_fk_created_by_user FOREIGN KEY ( created_by_user_id ) REFERENCES daas_iam_user ( id ),
    CONSTRAINT daas_garage_vehicle_fk_created_with_token FOREIGN KEY ( created_with_token_id ) REFERENCES daas_iam_token ( id ),
    CONSTRAINT daas_garage_vehicle_fk_last_modified_by_application FOREIGN KEY ( last_modified_by_application_id ) REFERENCES daas_iam_application ( id ),
    CONSTRAINT daas_garage_vehicle_fk_last_modified_by_user FOREIGN KEY ( last_modified_by_user_id ) REFERENCES daas_iam_user ( id ),
    CONSTRAINT daas_garage_vehicle_fk_last_modified_with_token FOREIGN KEY ( last_modified_with_token_id ) REFERENCES daas_iam_token ( id )
);

CREATE INDEX daas_garage_vehicle_idx_status ON
    daas_garage_vehicle (
        status
    );

CREATE INDEX daas_garage_vehicle_idx_type ON
    daas_garage_vehicle (
        type
    );

CREATE INDEX daas_garage_vehicle_idx_created_at ON
    daas_garage_vehicle (
        created_at
    );

CREATE INDEX daas_garage_vehicle_idx_created_by_application_id ON
    daas_garage_vehicle (
        created_by_application_id
    );

CREATE INDEX daas_garage_vehicle_idx_created_by_user_id ON
    daas_garage_vehicle (
        created_by_user_id
    );

CREATE INDEX daas_garage_vehicle_idx_created_with_token_id ON
    daas_garage_vehicle (
        created_with_token_id
    );

CREATE INDEX daas_garage_vehicle_idx_last_modified_at ON
    daas_garage_vehicle (
        last_modified_at
    );

CREATE INDEX daas_garage_vehicle_idx_last_modified_by_application_id ON
    daas_garage_vehicle (
        last_modified_by_application_id
    );

CREATE INDEX daas_garage_vehicle_idx_last_modified_by_user_id ON
    daas_garage_vehicle (
        last_modified_by_user_id
    );

CREATE INDEX daas_garage_vehicle_idx_last_modified_with_token_id ON
    daas_garage_vehicle (
        last_modified_with_token_id
    );

COMMIT;