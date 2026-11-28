-- Initialize multiple databases for Grand Vista Microservices
CREATE DATABASE auth_db;
CREATE DATABASE room_db;
CREATE DATABASE booking_db;
CREATE DATABASE payment_db;

GRANT ALL PRIVILEGES ON DATABASE auth_db TO postgres;
GRANT ALL PRIVILEGES ON DATABASE room_db TO postgres;
GRANT ALL PRIVILEGES ON DATABASE booking_db TO postgres;
GRANT ALL PRIVILEGES ON DATABASE payment_db TO postgres;

