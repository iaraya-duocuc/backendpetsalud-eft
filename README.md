# PETSALUD

Desde la raíz del repositorio, con Java 17+ y Docker en ejecución:

```bash
docker build -t petsalud-db ./db_petsalud
docker run -d --name petsalud-db -p 127.0.0.1:3306:3306 petsalud-db
```

Para iniciar el backend principal cuando MySQL esté listo:

```bash
sh ./mvnw spring-boot:run
```

## Identidad y perfiles

Con MySQL en ejecución, estos comandos inician un solo servicio para usuarios y mascotas en el puerto 8081. No hace falta iniciar el backend principal.

```bash
sh ./mvnw -f identidad/pom.xml package
export PETSALUD_JWT_SECRET="$(openssl rand -base64 32)"
java -jar identidad/target/identidad-0.0.1-SNAPSHOT.jar \
  --spring.config.additional-location=file:./src/main/resources/application.properties
```

Registra un cliente en `POST /api/usuarios/registro` e inicia sesión en `POST /api/login`. Ambos reciben `email` y `password` en JSON. Usa el `token` de la respuesta como `Authorization: Bearer <token>`.

- **ADMIN** puede listar y eliminar usuarios, editar perfiles y gestionar mascotas.
- **CLIENTE** puede consultar y editar perfiles y gestionar mascotas.
- **VETERINARIO** puede consultar perfiles individuales y mascotas.

La validación de propiedad de los recursos se añade en el siguiente incremento.

## Pruebas

```bash
sh ./mvnw test
sh ./mvnw -f identidad/pom.xml test
```
