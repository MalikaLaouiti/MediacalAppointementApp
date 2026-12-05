-- OPTIONNEL : les bases sont creees automatiquement par les services (createDatabaseIfNotExist=true).
-- A executer dans phpMyAdmin (onglet SQL) si vous preferez les creer vous-meme.
CREATE DATABASE IF NOT EXISTS auth_db         CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS doctor_db       CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS appointment_db  CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

-- Pour donner le role ADMIN a un compte cree via l'inscription :
-- USE auth_db;
-- UPDATE users SET role = 'ADMIN' WHERE email = 'votre@email.com';
