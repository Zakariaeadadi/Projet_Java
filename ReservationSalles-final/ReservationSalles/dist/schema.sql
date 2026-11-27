CREATE DATABASE IF NOT EXISTS ReservationDB CHARACTER SET utf8mb4;
USE ReservationDB;

CREATE TABLE IF NOT EXISTS Utilisateur (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  motDePasse VARCHAR(64) NOT NULL,           -- SHA-256 hexa
  role ENUM('ADMIN','USER') NOT NULL DEFAULT 'USER'
);

CREATE TABLE IF NOT EXISTS Salle (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nom VARCHAR(100) NOT NULL UNIQUE,
  type VARCHAR(50) NOT NULL,
  capacite INT NOT NULL CHECK (capacite > 0),
  disponible BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS Reservation (
  id INT AUTO_INCREMENT PRIMARY KEY,
  idUtilisateur INT NOT NULL,
  idSalle INT NOT NULL,
  date DATE NOT NULL,
  heureDebut TIME NOT NULL,
  heureFin TIME NOT NULL,
  motif VARCHAR(255),
  statut ENUM('CONFIRMEE','ANNULEE') NOT NULL DEFAULT 'CONFIRMEE',
  CONSTRAINT fk_res_user  FOREIGN KEY (idUtilisateur) REFERENCES Utilisateur(id) ON DELETE CASCADE,
  CONSTRAINT fk_res_salle FOREIGN KEY (idSalle)       REFERENCES Salle(id)       ON DELETE CASCADE,
  CONSTRAINT chk_heures CHECK (heureFin > heureDebut)
);

-- Données de test (mots de passe : admin123 / user123)
INSERT INTO Utilisateur (nom,email,motDePasse,role) VALUES
 ('Administrateur','admin@ecole.ma',SHA2('admin123',256),'ADMIN'),
 ('Sara Alami','sara@ecole.ma',SHA2('user123',256),'USER'),
 ('Omar Benani','omar@ecole.ma',SHA2('user123',256),'USER');

INSERT INTO Salle (nom,type,capacite,disponible) VALUES
 ('A101','Cours',40,TRUE),
 ('Labo-Info 1','Laboratoire',25,TRUE),
 ('Amphi B','Amphithéâtre',200,TRUE),
 ('Salle Réunion','Réunion',12,FALSE);

INSERT INTO Reservation (idUtilisateur,idSalle,date,heureDebut,heureFin,motif,statut) VALUES
 (2,1,CURDATE(),'09:00','11:00','Cours Java','CONFIRMEE'),
 (3,2,CURDATE(),'14:00','16:00','TP Réseaux','CONFIRMEE');
