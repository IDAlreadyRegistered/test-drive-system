CREATE TABLE dealer (
    id CHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    city VARCHAR(50) NOT NULL,
    address VARCHAR(200) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    business_open TIME NOT NULL,
    business_close TIME NOT NULL,
    CONSTRAINT ck_dealer_hours CHECK (business_open < business_close),
    INDEX idx_dealer_city (city)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE account (
    id CHAR(36) PRIMARY KEY,
    username VARCHAR(40) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    dealer_id CHAR(36),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_account_username (username),
    FOREIGN KEY (dealer_id) REFERENCES dealer(id),
    CONSTRAINT ck_account_role CHECK (
        (role = 'CUSTOMER' AND dealer_id IS NULL) OR
        (role = 'STORE_ADMIN' AND dealer_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE vehicle_model (
    id CHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    image_path VARCHAR(200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE dealer_model (
    id CHAR(36) PRIMARY KEY,
    dealer_id CHAR(36) NOT NULL,
    model_id CHAR(36) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_dealer_model (dealer_id, model_id),
    FOREIGN KEY (dealer_id) REFERENCES dealer(id),
    FOREIGN KEY (model_id) REFERENCES vehicle_model(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE test_drive_slot (
    id CHAR(36) PRIMARY KEY,
    dealer_model_id CHAR(36) NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    capacity INT NOT NULL,
    allocated_count INT NOT NULL DEFAULT 0,
    open BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_slot_time (dealer_model_id, start_at),
    FOREIGN KEY (dealer_model_id) REFERENCES dealer_model(id),
    CONSTRAINT ck_slot_time CHECK (end_at = TIMESTAMPADD(HOUR, 1, start_at) AND MINUTE(start_at)=0 AND SECOND(start_at)=0 AND MICROSECOND(start_at)=0),
    CONSTRAINT ck_slot_capacity CHECK (capacity BETWEEN 1 AND 20 AND allocated_count BETWEEN 0 AND capacity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE reservation (
    id CHAR(36) PRIMARY KEY,
    reservation_no CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    slot_id CHAR(36) NOT NULL,
    dealer_id CHAR(36) NOT NULL,
    model_id CHAR(36) NOT NULL,
    dealer_name VARCHAR(100) NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    dealer_address VARCHAR(200) NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    contact_name VARCHAR(30) NOT NULL,
    contact_phone VARCHAR(11) NOT NULL,
    note VARCHAR(200) NOT NULL,
    notice_version VARCHAR(20) NOT NULL,
    request_key VARCHAR(36) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_reservation_no (reservation_no),
    UNIQUE KEY uk_reservation_request (user_id, request_key),
    INDEX idx_reservation_user_time (user_id, status, start_at),
    INDEX idx_reservation_dealer_time (dealer_id, start_at, status),
    INDEX idx_reservation_expiry (status, start_at),
    FOREIGN KEY (user_id) REFERENCES account(id),
    FOREIGN KEY (slot_id) REFERENCES test_drive_slot(id),
    FOREIGN KEY (dealer_id) REFERENCES dealer(id),
    FOREIGN KEY (model_id) REFERENCES vehicle_model(id),
    CONSTRAINT ck_reservation_status CHECK (status IN ('PENDING','CONFIRMED','CANCELLED','REJECTED','EXPIRED','COMPLETED','NO_SHOW')),
    CONSTRAINT ck_reservation_time CHECK (start_at < end_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE reservation_history (
    id CHAR(36) PRIMARY KEY,
    reservation_id CHAR(36) NOT NULL,
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    actor_id VARCHAR(36) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    reason VARCHAR(200) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    FOREIGN KEY (reservation_id) REFERENCES reservation(id),
    INDEX idx_history_reservation (reservation_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE operation_audit (
    id CHAR(36) PRIMARY KEY,
    actor_id CHAR(36) NOT NULL,
    dealer_id CHAR(36) NOT NULL,
    resource_type VARCHAR(30) NOT NULL,
    resource_id CHAR(36) NOT NULL,
    before_value TEXT NOT NULL,
    after_value TEXT NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_audit_dealer (dealer_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Spring Session JDBC 3.5 MySQL schema, with the framework's expected names/types.
CREATE TABLE SPRING_SESSION (
    PRIMARY_ID CHAR(36) NOT NULL PRIMARY KEY,
    SESSION_ID CHAR(36) NOT NULL,
    CREATION_TIME BIGINT NOT NULL,
    LAST_ACCESS_TIME BIGINT NOT NULL,
    MAX_INACTIVE_INTERVAL INT NOT NULL,
    EXPIRY_TIME BIGINT NOT NULL,
    PRINCIPAL_NAME VARCHAR(100),
    UNIQUE KEY SPRING_SESSION_IX1 (SESSION_ID),
    INDEX SPRING_SESSION_IX2 (EXPIRY_TIME),
    INDEX SPRING_SESSION_IX3 (PRINCIPAL_NAME)
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC;
CREATE TABLE SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36) NOT NULL,
    ATTRIBUTE_NAME VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES BLOB NOT NULL,
    PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    FOREIGN KEY (SESSION_PRIMARY_ID) REFERENCES SPRING_SESSION(PRIMARY_ID) ON DELETE CASCADE
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC;
