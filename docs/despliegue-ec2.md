# Despliegue en el EC2

Esta guía sigue el orden del documento de arquitectura. Los pasos 1 a 4 se hacen **una sola vez** y sirven a los 3 proyectos, porque la infra compartida vive en este repo.

## 1. Preparar el servidor

1. En AWS, crea un snapshot del volumen antes de tocar nada.
2. Detén la instancia y cámbiala a **t3.large**. Si no se puede, usa t3.medium y agrega swap:
   ```bash
   sudo fallocate -l 4G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```
3. Asigna una **Elastic IP** y actualízala en DuckDNS.
4. En el Security Group deja abiertos solo 22 (tu IP), 80 y 443. Cierra 3306, 5173, 8080, 8081, 8089 y cualquier otro.
5. Borra los contenedores y la red de prácticas anteriores. **Revisa antes qué vas a borrar.**
   ```bash
   docker ps -a
   docker rm -f backend1 backend2 pmng-servicios pmng-cliente zealous_poitras
   docker network rm test-net
   ```
   El MySQL viejo (`pmng-persistance`) se puede apagar cuando ya no lo necesites. Su volumen `pmng-mysql-data` guarda la base `people-dev`: si te sirve algo de ahí, respáldalo primero con `docker exec pmng-persistance mysqldump ...`.

## 2. Infra compartida (nginx, mysql y certbot)

```bash
git clone https://github.com/GPDS-1/pro-1.git ~/pro-1
cd ~/pro-1/infra

# Reusar el certificado que ya existe en ~/environment
mkdir -p certbot
sudo cp -a ~/environment/certbot/conf certbot/conf     # ajusta la ruta si es distinta
mkdir -p certbot/www

# Carpeta donde cada pipeline deja sus rutas
sudo mkdir -p /srv/proxy/conf.d/routes
sudo chown -R jenkins:jenkins /srv/proxy/conf.d/routes

cp .env.example .env && nano .env      # contraseñas reales
docker compose -f ~/environment/docker-compose.yml down   # apaga el nginx/certbot anterior (libera 80/443)
docker compose up -d
docker compose ps
```

- `infra/mysql/init.sh` crea `pro1_db`, `pro2_db` y `pro3_db`, cada una con su usuario. Solo corre la primera vez, con el volumen vacío. Pásale a cada equipo **su** contraseña.
- Para comprobar: `curl -I https://juanma021.duckdns.org/` responde 200 con la página índice.

## 3. Jenkins en `/jenkins/`

```bash
sudo systemctl edit jenkins
# Agrega:
# [Service]
# Environment="JENKINS_PREFIX=/jenkins"
sudo systemctl daemon-reload && sudo systemctl restart jenkins

sudo usermod -aG docker jenkins && sudo systemctl restart jenkins
```

Después, en *Manage Jenkins → System*, pon la **Jenkins URL** `https://juanma021.duckdns.org/jenkins/`.

## 4. Credenciales en Jenkins (tipo "Secret text")

| ID | Valor |
|---|---|
| `pro1-db-pass` | el `PRO1_DB_PASS` de `infra/.env` |
| `pro1-jwt-secret` | 32 caracteres o más al azar (`openssl rand -base64 48`) |
| `pro1-inbound-api-key` | llave que la Cafetería da a Tienda y Repartidores (`openssl rand -hex 24`) |
| `pro1-tienda-api-key` | llave que te da el equipo de la Tienda (mientras no la tengas, pon `pendiente`) |
| `pro1-repartidores-api-key` | llave que te da el equipo de Repartidores (mientras no la tengas, pon `pendiente`) |

Mientras una llave diga `pendiente`, la Cafetería funciona igual: los pedidos y las entregas quedan en *Pendiente de envío* y se mandan solos cuando la llave sea correcta.

## 5. Jobs de pro-1

Crea dos jobs de tipo **Pipeline → Pipeline script from SCM**:

| Job | Repo | Script Path |
|---|---|---|
| `pro1-backend-prod` | `https://github.com/GPDS-1/pro-1.git` (rama `prod`) | `backend/Jenkinsfile` |
| `pro1-frontend-prod` | el mismo | `frontend/Jenkinsfile` |

Los jobs de pruebas usan la rama `test` y los scripts `backend/Jenkinsfile.test`
y `frontend/Jenkinsfile.test`. Los jobs de producción usan
`docker-compose.prod.yml`; test y prod conservan contenedores separados y usan
la instancia MySQL compartida.

En ambos activa *GitHub hook trigger for GITScm polling*. En GitHub, ve a *Settings → Webhooks* y agrega `https://juanma021.duckdns.org/jenkins/github-webhook/` (content type `application/json`).

La primera vez lanza cada job con **Build Now**. `changeset` no detecta cambios en el primer build, por eso los Jenkinsfile también corren cuando los dispara un usuario.

## 6. Verificar

```bash
curl https://juanma021.duckdns.org/pro-1-api/health     # {"status":"UP",...}
curl -I https://juanma021.duckdns.org/pro-1/            # 200
```

Entra a `https://juanma021.duckdns.org/pro-1/` con `gerente` / `gerente123`. **Cambia esa contraseña** en *Usuarios*. Para que no se cargue el menú de ejemplo, agrega `SEED_DEMO_DATA=false` en el entorno del job antes del primer arranque.

## Problemas comunes

| Síntoma | Causa |
|---|---|
| `Exited (137)` en `pro1-api` | Se quedó sin memoria. Revisa `free -h` y el swap. |
| 502 en `/pro-1-api/` | El backend sigue arrancando (tarda unos 30 s) o se cayó: `docker logs pro1-api`. |
| `Access denied for user 'pro1'` | `pro1-db-pass` no coincide con `PRO1_DB_PASS`, o `init.sh` no corrió porque el volumen ya existía. |
| `JWT_SECRET debe tener al menos 32 caracteres` | Falta la credencial `pro1-jwt-secret`. |
| Pedidos siempre en *Pendiente de envío* | Llave equivocada, o el contenedor no alcanza la URL pública (hairpin). En el segundo caso, descomenta `extra_hosts` en `docker-compose.yml`. |
| El pipeline no hace nada | `changeset` no vio cambios en `backend/**`. Usa **Build Now**. |
