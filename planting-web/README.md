# Planting Web (Member 3)

Planting-batch management and Reports 1 to 3 for the Community Gardens project.

## Run

Requires Java 17+ and MySQL with `GRP04 Project DB V01.sql` loaded. Maven is automatically installed with the wrapper script.

Defaults if not set: `DB_USER=root`, `DB_PASSWORD` empty, `DB_URL=jdbc:mysql://localhost:3306/G04_V01?serverTimezone=Asia/Manila`.

### Linux
```bash
export DB_USER=root
export DB_PASSWORD=your-password
# optional, only if MySQL is not on localhost:3306
export DB_URL=jdbc:mysql://localhost:3306/G04_V01
./mvnw spring-boot:run
```

### Windows
```bat
set DB_USER=root
set DB_PASSWORD=your-password
rem optional, only if MySQL is not on localhost:3306
set DB_URL=jdbc:mysql://localhost:3306/G04_V01
mvnw.cmd spring-boot:run
```

Open http://localhost:8080.

## Test

```bash
./mvnw test
```
