# PETSALUD

Desde la raíz del repositorio, con Java 17+ y Docker en ejecución:

```bash
docker build -t petsalud-db ./db_petsalud
docker run -d --name petsalud-db -p 127.0.0.1:3306:3306 petsalud-db
```

Cuando MySQL esté listo en el puerto 3306:

```bash
sh ./mvnw spring-boot:run
```

## Pruebas

```bash
sh ./mvnw test
```
