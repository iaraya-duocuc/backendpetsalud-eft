# PETSALUD EFT

Requiere Java 17+, Docker y Postman. Ejecuta los comandos desde la raíz del repositorio.

## 1. Inicia MySQL

```bash
docker build -t petsalud-db ./db_petsalud
docker run -d --name petsalud-db -p 127.0.0.1:3306:3306 petsalud-db
```

El Dockerfile crea `letrasypapeles_db` y el usuario con el que se conecta el backend. Si el contenedor ya existe y está detenido, ejecuta `docker start petsalud-db`. 

## 2. Inicia ambos servicios

Genera una clave una sola vez con `openssl rand -base64 32`. Usa el mismo valor de `PETSALUD_JWT_SECRET` en ambas terminales.

**Terminal 1 · Backend principal (8080)**

```bash
export PETSALUD_JWT_SECRET='<clave generada>'
PETSALUD_RECORDATORIOS_CRON='*/2 * * * * *' sh ./mvnw spring-boot:run
```

El intervalo de dos segundos permite comprobar el recordatorio en la colección clínica.

**Terminal 2 · Identidad (8081)**

```bash
export PETSALUD_JWT_SECRET='<misma clave>'
sh ./mvnw -f identidad/pom.xml package
java -jar identidad/target/identidad-0.0.1-SNAPSHOT.jar \
  --spring.config.additional-location=file:./src/main/resources/application.properties
```

## 3. Crea las cuentas de prueba

Con el backend iniciado, abre tu cliente MySQL y conéctate a `127.0.0.1:3306`, base `letrasypapeles_db`, con el usuario y la contraseña del Dockerfile. Pega este SQL una sola vez. Si solo ejecutas el flujo comercial, basta el primer `INSERT`.

```sql
INSERT INTO usuarios (email, password, rol)
VALUES ('admin@petsalud.test', '$2y$10$wbxULU4MkmYI04nz7yF5B.wEcMVKTp92W1GiXGOBneGmw69q3Kj3K', 'ADMIN');

INSERT INTO usuarios (email, password, rol)
VALUES ('vet@petsalud.test', '$2y$10$w/Jwd9f4M5s04HTmHmHkTecVJtLTqL1BRoTnpLomjcqVQgFbPoljy', 'VETERINARIO');

SELECT id AS veterinarioId FROM usuarios WHERE email = 'vet@petsalud.test';
```

| Variables de Postman | Correo | Contraseña de prueba |
|---|---|---|
| `adminEmail` / `adminPassword` | `admin@petsalud.test` | `1234` |
| `veterinarioEmail` / `veterinarioPassword` | `vet@petsalud.test` | `1234` |

Para el flujo clínico, copia el ID devuelto por el `SELECT` en `veterinarioId`. Las colecciones crean su propio cliente. Usa estas cuentas solo en la base de demostración.

## 4. Ejecuta las colecciones de Postman

| Colección | Variables de cuenta | Verificación |
|---|---|---|
| [Flujo clínico](postman/flujo-clinico-eft.postman_collection.json) | `adminEmail`, `adminPassword`, `veterinarioEmail`, `veterinarioPassword`, `veterinarioId` | Disponibilidad, cita, doble reserva, expediente y recordatorio. |
| [Flujo comercial](postman/flujo-comercial-eft.postman_collection.json) | `adminEmail`, `adminPassword` | Venta, stock por sucursal, reposición, puntos y reporte. |

1. Importa la colección y completa las variables de la tabla. Ajusta `baseUrl` e `identidadUrl` si cambias los puertos.
2. Abre la solicitud **01** y pulsa **Send**. Continúa con las solicitudes numeradas de la misma colección. Cada inicio de sesión guarda su JWT en **Variables** para que los pasos siguientes lo usen automáticamente.
3. En el flujo clínico, si el recordatorio aún no aparece, espera unos segundos y vuelve a enviar la consulta de la bandeja.

### Permisos en Identidad

| Rol | Acceso |
|---|---|
| `ADMIN` | Listar y eliminar usuarios, editar perfiles y gestionar mascotas. |
| `CLIENTE` | Consultar y editar su perfil y gestionar sus mascotas. |
| `VETERINARIO` | Consultar perfiles individuales y mascotas. |

## Contratos y cobertura

Swagger UI está disponible en el [backend principal](http://127.0.0.1:8080/swagger-ui.html) y en [Identidad](http://127.0.0.1:8081/swagger-ui.html). Los contratos están en `/v3/api-docs` y `/v3/api-docs.yaml`. Las respuestas HAL usan `Accept: application/hal+json` y exponen su navegación en `_links`.

Importa [OpenAPI y HAL](postman/openapi-hal-eft.postman_collection.json) y envía las solicitudes **01 a 06** con **Send**. La colección crea su propio cliente y guarda el JWT y el enlace HAL.

```bash
sh ./mvnw clean verify
sh ./mvnw -f identidad/pom.xml clean verify
```

Informes JaCoCo en HTML, XML y CSV en [backend principal](target/site/jacoco/index.html) e [Identidad](identidad/target/site/jacoco/index.html).
