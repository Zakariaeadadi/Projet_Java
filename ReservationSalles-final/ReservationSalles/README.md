# Réservation de salles — Java avancée (Swing + JDBC + Sockets TCP)

## Architecture (packages `com.reservation.*`)
| Package | Rôle |
|---|---|
| `model` | Entités Serializable : Utilisateur, Salle, Reservation |
| `common` | Protocole réseau : Request, Response, Action, Query |
| `config` | `AppConfig` (lit config.properties), `DatabaseConnection` |
| `dao` | **Interfaces DAO** : UtilisateurDAO, SalleDAO, ReservationDAO |
| `dao.impl` | **Implémentations JDBC** : *DAOImpl |
| `server` | ReservationServer (port 5000), ClientHandler (Runnable, 1 thread/client) |
| `client` | ReservationClient, LoginFrame, MainFrame, Async (SwingWorker) |
| `util` | FileManager (logs.txt, CSV, sérialisation), Hash (SHA-256) |
| `test` | Tests (auth, CRUD, 3 clients, concurrence, fichiers, perte de connexion) |

## Configuration (config.properties)
Aucun mot de passe, URL ou port dans le code. Fichier cherché dans : `-Dconfig.file=...`, dossier courant, dossier du jar.

## Installation
1. `sql/schema.sql` dans MySQL.
2. Driver `mysql-connector-j` dans `lib/` (sources) ou à côté des jars (dist/, renommé `mysql-connector-j.jar`).
3. Sources : `./build.sh` puis `./run-server.sh` et `./run-client.sh` (versions `.bat` pour Windows).
4. Jars : voir `dist/LISEZMOI.txt`.

## Tests
`./run-tests.sh` (serveur + MySQL démarrés) — `./run-tests.sh offline` (fichiers uniquement)

## Correspondance avec l'énoncé
| Exigence | Où |
|---|---|
| Tables + clés | sql/schema.sql |
| DatabaseConnection + CRUD JDBC (pattern DAO) | config/, dao/, dao/impl/ |
| ServerSocket 5000 / Socket client | server/, client/ReservationClient |
| Request / Response Serializable + ObjectStreams | common/, ClientHandler |
| Threads + synchronisation anti-conflit | ClientHandler, ReservationDAOImpl (LOCK + vérif. BD) |
| Swing : login, dashboard, JTable CRUD + recherche, admin salles | client/LoginFrame, MainFrame |
| SwingWorker | client/Async |
| logs.txt, CSV, sérialisation | util/FileManager |
