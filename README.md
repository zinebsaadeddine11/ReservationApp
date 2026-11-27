# AppReservation

Application Java de gestion des réservations de salles.

## Technologies

- Java 17 et Swing
- PostgreSQL et JDBC
- Sockets TCP et sérialisation Java
- Maven et JUnit

## Installation de la base

Dans PowerShell, à la racine du projet :

```powershell
.\scripts\setup-db.ps1
```

Le script crée la base `ReservationDB`, les tables et des données de démonstration.

## Lancement de l’application

Ouvre deux fenêtres PowerShell à la racine du projet.

Dans la première, configure la connexion PostgreSQL et démarre le serveur :

```powershell
$env:APP_DB_URL = "jdbc:postgresql://localhost:5432/ReservationDB"
$env:APP_DB_USER = "postgres"
$env:APP_DB_PASSWORD = Read-Host "Mot de passe PostgreSQL"
java -jar target\app-reservation-1.0.0-server.jar
```

Dans la deuxième, démarre l’interface :

```powershell
java -jar target\app-reservation-1.0.0-client.jar
```

## Comptes de démonstration

- Administrateur : `ahmed.admin@gmail.com` / `Admin123!`
- Utilisateur : `ahlam.taqi@gmail.com` / `User123!`

## Fonctionnalités

- Connexion et consultation des salles
- Création, modification, recherche et annulation de réservations
- Gestion des salles par l’administrateur
- Export CSV, sauvegarde binaire et journalisation
- Prévention des réservations qui se chevauchent

## Compiler et tester

```powershell
mvn clean package
mvn test
```
