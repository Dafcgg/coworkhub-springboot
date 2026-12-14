-- Script complementario de datos de prueba adicionales (referencia / ejecución manual).
-- Nota: con spring.jpa.hibernate.ddl-auto=create, Hibernate ejecuta automáticamente import.sql.
-- Este archivo permite poblar registros adicionales sin colisionar con los IDs iniciales de import.sql.

INSERT IGNORE INTO locations (id, name, city, address, opening_time, closing_time)
VALUES (3, 'Sede Poblado', 'Medellín', 'Carrera 43A # 1-50', '07:00:00', '21:00:00');

INSERT IGNORE INTO equipment (id, name)
VALUES (5, 'Sistema de Audio Bose');

INSERT IGNORE INTO rooms (id, name, type, capacity, hourly_rate, active, location_id)
VALUES (7, 'Sala Medellín', 'MEETING_ROOM', 8, 55000.00, 1, 3);

INSERT IGNORE INTO room_equipment (room_id, equipment_id)
VALUES (7, 5);

INSERT IGNORE INTO additional_services (id, name, unit_price)
VALUES (4, 'Estación de Agua y Snacks', 15000.00);

INSERT IGNORE INTO membership_plans (id, name, included_hours_per_month, overage_discount, max_active_bookings)
VALUES (4, 'Plan Corporativo Plus', 80, 35.00, 15);
