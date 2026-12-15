$ErrorActionPreference = "Stop"
if (-not (Test-Path ".env")) {
    Write-Error "Создайте .env из .env.example в корне проекта и заполните секретные значения."
    exit 1
}
& docker compose --env-file .env -f backend/docker-compose.yml up -d --build --wait
Write-Host "Backend: http://localhost:8080/swagger-ui.html"
