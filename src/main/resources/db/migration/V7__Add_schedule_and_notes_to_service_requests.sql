-- Data agendada e observações da ordem de serviço (schema de referência, seção 3 do Mapa)
ALTER TABLE service_requests ADD COLUMN scheduled_at TIMESTAMP;
ALTER TABLE service_requests ADD COLUMN notes TEXT;

CREATE INDEX idx_requests_status ON service_requests (status);
