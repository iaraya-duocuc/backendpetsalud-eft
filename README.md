# PETSALUD EFT

## Arranque local

Requiere Java 17+, Docker y Postman. Ejecuta desde la raíz del repositorio.

```bash
docker build -t petsalud-db ./db_petsalud
docker run -d --name petsalud-db -p 127.0.0.1:3306:3306 petsalud-db
export PETSALUD_JWT_SECRET="$(openssl rand -base64 32)"
```

Usa el mismo valor de `PETSALUD_JWT_SECRET` en las dos terminales. Con MySQL listo, inicia el backend principal en el puerto 8080. El intervalo de dos segundos permite comprobar el recordatorio con la colección clínica.

```bash
PETSALUD_RECORDATORIOS_CRON='*/2 * * * * *' sh ./mvnw spring-boot:run
```

En la otra terminal, inicia Identidad en el puerto 8081.

```bash
sh ./mvnw -f identidad/pom.xml package
java -jar identidad/target/identidad-0.0.1-SNAPSHOT.jar \
  --spring.config.additional-location=file:./src/main/resources/application.properties
```

## Flujos en Postman

| Colección | Variables de cuenta | Verificación |
|---|---|---|
| [Flujo clínico](postman/flujo-clinico-eft.postman_collection.json) | `adminEmail`, `adminPassword`, `veterinarioEmail`, `veterinarioPassword`, `veterinarioId` | Disponibilidad, cita, doble reserva, expediente y recordatorio. |
| [Flujo comercial](postman/flujo-comercial-eft.postman_collection.json) | `adminEmail`, `adminPassword` | Venta, stock por sucursal, reposición, puntos y reporte. |

Importa la colección, completa las variables con cuentas de demostración y usa **Run collection**. En una base vacía, carga primero las cuentas `ADMIN` y `VETERINARIO` en `usuarios` con contraseñas BCrypt. Las colecciones crean su propio cliente, obtienen los JWT de Identidad y conservan los datos de la ejecución. Ajusta `baseUrl` e `identidadUrl` si cambias los puertos.

### Permisos en Identidad

| Rol | Acceso |
|---|---|
| `ADMIN` | Listar y eliminar usuarios, editar perfiles y gestionar mascotas. |
| `CLIENTE` | Consultar y editar su perfil y gestionar sus mascotas. |
| `VETERINARIO` | Consultar perfiles individuales y mascotas. |

## Contratos y cobertura

Swagger UI está disponible en el [backend principal](http://127.0.0.1:8080/swagger-ui.html) y en [Identidad](http://127.0.0.1:8081/swagger-ui.html). Los contratos están en `/v3/api-docs` y `/v3/api-docs.yaml`. Las respuestas HAL usan `Accept: application/hal+json` y exponen su navegación en `_links`.

```bash
sh ./mvnw clean verify
sh ./mvnw -f identidad/pom.xml clean verify
```

Informes JaCoCo en HTML, XML y CSV en [backend principal](target/site/jacoco/index.html) e [Identidad](identidad/target/site/jacoco/index.html).
