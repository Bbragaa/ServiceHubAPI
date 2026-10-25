-- Papel ADMIN (Aula 9): administra usuários e qualquer serviço da plataforma
ALTER TABLE users DROP CONSTRAINT users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('ADMIN', 'PROVIDER', 'CLIENT'));

-- Administrador inicial. Senha: senha123 (mesmo hash dos usuários de exemplo do V3)
INSERT INTO users (full_name, email, password_hash, role) VALUES
('Administrador ServiceHub', 'admin@servicehub.com', '$2a$10$2NipnpRF5GNnbqTnfaEhOeFyvZJVAatLHrIwJw/3dYPM8SMmtXzdW', 'ADMIN');
