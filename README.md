# AppReservation

Application Java 17 de gestion des réservations de salles : interface Swing, serveur TCP multiclient, JDBC PostgreSQL et sérialisation des messages. Le dépôt contient les sources, les scripts SQL, un script PowerShell d'initialisation et des tests d'intégration automatisés sur H2.

## Prérequis

- JDK 17 ou plus récent.
- Maven 3.9 ou plus récent (`mvn`).
- Pour l'exécution réelle : PostgreSQL 14+ et un compte autorisé à créer/lire les tables.

Le service PostgreSQL local a été détecté dans l'environnement de développement, mais aucun mot de passe n'est configuré ou disponible ici. La base réelle `ReservationDB` n'a donc pas été créée depuis cette session. Utilisez le script ci-dessous avec vos propres identifiants.

## Création de la base PostgreSQL

Depuis la racine du projet, le script demande le mot de passe sans l'écrire dans les fichiers, crée la base si nécessaire et applique `db/schema.sql` :

```powershell
.\scripts\setup-db.ps1
```

Paramètres facultatifs :

```powershell
.\scripts\setup-db.ps1 -HostName localhost -Port 5432 -DatabaseUser postgres
```

`db/create-database.sql` contient aussi la commande SQL de création de la base. `db/schema.sql` crée les trois tables demandées, leurs relations/index, et des salles et comptes de démonstration.

Si l'initialisation signale qu'une table existe déjà mais qu'il manque une colonne, la base contient un ancien schéma incompatible. Si elle ne contient aucune donnée à conserver, supprimez uniquement les tables de l'application (`"Reservation"`, `"Salle"`, `"Utilisateur"`) puis relancez le script. Le fichier SQL est appliqué en transaction : une erreur ne laisse pas un nouveau schéma à moitié créé.

Comptes de démonstration (à remplacer avant tout usage réel) :

| Rôle | E-mail | Mot de passe initial |
|---|---|---|
| Administrateur | `admin@reservation.local` | `Admin123!` |
| Utilisateur | `user@reservation.local` | `User123!` |

La connexion JDBC se configure sans secret intégré au projet :

```powershell
$env:APP_DB_URL = "jdbc:postgresql://localhost:5432/ReservationDB"
$env:APP_DB_USER = "postgres"
$secure = Read-Host "Mot de passe PostgreSQL" -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try { $env:APP_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
```

Les mêmes paramètres sont surchargeables par propriétés Java `app.db.url`, `app.db.user` et `app.db.password`.

## Compilation et lancement

```powershell
mvn clean package
```

Dans deux terminaux PowerShell, après configuration des variables PostgreSQL ci-dessus :

```powershell
java -cp target\app-reservation-1.0.0.jar fr.appreservation.server.ReservationServerApp
```

```powershell
java -jar target\app-reservation-1.0.0.jar
```

Le serveur écoute sur le port TCP `5000` par défaut. `APP_SERVER_PORT` / `-Dapp.server.port=...` modifie le port; `APP_SERVER_HOST` / `-Dapp.server.host=...` modifie l'hôte du client.

## Fonctionnalités

- Connexion par e-mail/mot de passe et sessions serveur à durée limitée.
- Consultation des salles, tableau de bord, recherche et tableau Swing des réservations.
- Ajout, modification, annulation et consultation des réservations; seuls leurs propriétaires ou un administrateur peuvent les modifier/annuler.
- CRUD des salles réservé au rôle administrateur.
- Export CSV, sauvegarde et lecture d'une sauvegarde binaire sérialisée.
- Journal `logs.txt` horodaté avec utilisateur, opération et résultat.
- Opérations réseau et JDBC exécutées hors de l'EDT Swing.

Pour empêcher atomiquement deux créneaux qui se chevauchent, chaque transaction verrouille (`SELECT ... FOR UPDATE`) la ligne PostgreSQL de la salle avant de rechercher les conflits et d'insérer/modifier la réservation. Les intervalles adjacents sont permis; une réservation annulée ne bloque plus le créneau. Le verrouillage ordonné des salles lors d'un déplacement de réservation évite les interblocages.

Le protocole TCP utilise `Request`/`Response` sérialisés, un `ClientHandler implements Runnable` par connexion, des délais réseau et un filtre de désérialisation qui limite les classes et la taille des objets reçus.

## Tests

```powershell
mvn test
```

Les tests utilisent une base H2 locale en mémoire (mode PostgreSQL) et ne nécessitent ni serveur PostgreSQL distant ni Docker. Ils valident l'authentification, les opérations CRUD, la course de trois clients TCP sur des plages qui se chevauchent (un seul succès), le journal, les fichiers CSV/binaires et l'erreur explicite si le serveur est arrêté.

## Organisation

```text
src/main/java/fr/appreservation/
  client/       client TCP et interface Swing
  db/           connexion JDBC
  model/        utilisateur, salle, réservation, session, statistiques
  protocol/     Request, Response et actions sérialisées
  security/     gestion des sessions
  server/       serveur TCP et ClientHandler multithread
  service/      logique transactionnelle et fichiers
src/test/java/  tests JUnit d'intégration et de fichiers
db/             création de base et schéma PostgreSQL
scripts/        initialisation interactive PostgreSQL
```
