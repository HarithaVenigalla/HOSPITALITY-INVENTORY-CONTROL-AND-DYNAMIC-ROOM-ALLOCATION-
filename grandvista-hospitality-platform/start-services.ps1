# Grand Vista Platform - Start All Services and Keep Running
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   STARTING GRAND VISTA HOSPITALITY SERVICES PERMANENTLY   " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$baseDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# Clean previous processes
$ports = @(8761, 8080, 8081, 8082, 8083, 8084)
foreach ($port in $ports) {
    $conns = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
    if ($conns) {
        $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
        foreach ($p in $pids) {
            Stop-Process -Id $p -Force -ErrorAction SilentlyContinue
        }
    }
}

function Wait-ForPort($port, $name, $maxSeconds = 40) {
    Write-Host "Waiting for $name (Port $port)... " -NoNewline
    for ($i = 0; $i -lt $maxSeconds; $i++) {
        Start-Sleep -Seconds 1
        $conn = Test-NetConnection -ComputerName localhost -Port $port -WarningAction SilentlyContinue
        if ($conn.TcpTestSucceeded) {
            Write-Host "READY" -ForegroundColor Green
            return $true
        }
    }
    Write-Host "TIMEOUT" -ForegroundColor Red
    return $false
}

Write-Host "`nStarting Eureka Server (Port 8761)..."
Start-Process java -ArgumentList "-jar `"$baseDir\eureka-server\target\eureka-server-1.0.0.jar`""
Wait-ForPort 8761 "Eureka Server"

Write-Host "Starting Auth Service (Port 8081)..."
Start-Process java -ArgumentList "-jar `"$baseDir\auth-service\target\auth-service-1.0.0.jar`""
Wait-ForPort 8081 "Auth Service"

Write-Host "Starting Room Service (Port 8082)..."
Start-Process java -ArgumentList "-jar `"$baseDir\room-service\target\room-service-1.0.0.jar`""
Wait-ForPort 8082 "Room Service"

Write-Host "Starting Payment Service (Port 8084)..."
Start-Process java -ArgumentList "-jar `"$baseDir\payment-service\target\payment-service-1.0.0.jar`""
Wait-ForPort 8084 "Payment Service"

Write-Host "Starting Booking Service (Port 8083)..."
Start-Process java -ArgumentList "-jar `"$baseDir\booking-service\target\booking-service-1.0.0.jar`""
Wait-ForPort 8083 "Booking Service"

Write-Host "Starting API Gateway (Port 8080)..."
Start-Process java -ArgumentList "-jar `"$baseDir\api-gateway\target\api-gateway-1.0.0.jar`""
Wait-ForPort 8080 "API Gateway"

Write-Host "`nAll 6 microservices are running in the background!" -ForegroundColor Green
Write-Host "-> Eureka Dashboard: http://localhost:8761" -ForegroundColor Yellow
Write-Host "-> API Gateway:      http://localhost:8080" -ForegroundColor Yellow

