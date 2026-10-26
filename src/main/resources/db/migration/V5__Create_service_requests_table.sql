-- Agendamentos (bookings): um cliente contrata um serviço. Segue a tabela service_requests do schema de referência
CREATE TABLE service_requests (
    id          BIGSERIAL PRIMARY KEY,
    service_id  BIGINT         NOT NULL REFERENCES services (id) ON DELETE RESTRICT,
    client_id   BIGINT         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status      VARCHAR(30)    NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACCEPTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    -- Cópia do preço no momento da contratação: reajustes do serviço não alteram agendamentos existentes
    total_price NUMERIC(10, 2) NOT NULL CHECK (total_price > 0),
    created_at  TIMESTAMP DEFAULT NOW(),
    updated_at  TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_requests_service ON service_requests (service_id);
CREATE INDEX idx_requests_client ON service_requests (client_id);
