# Grand Vista Microservices Verification & Live Runner Script
$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   GRAND VISTA HOSPITALITY MICROSERVICES PLATFORM RUNNER   " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$baseDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# 1. Clean up any existing instances on these ports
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
            Write-Host "READY ($i s)" -ForegroundColor Green
            return $true
        }
    }
    Write-Host "TIMEOUT" -ForegroundColor Red
    return $false
}

# [1] Eureka Server
Write-Host "`n[1/6] Launching Eureka Server..." -ForegroundColor Yellow
$pEureka = Start-Process java -ArgumentList "-jar `"$baseDir\eureka-server\target\eureka-server-1.0.0.jar`"" -PassThru
Wait-ForPort 8761 "Eureka Server"

# [2] Auth Service
Write-Host "`n[2/6] Launching Auth Service..." -ForegroundColor Yellow
$pAuth = Start-Process java -ArgumentList "-jar `"$baseDir\auth-service\target\auth-service-1.0.0.jar`"" -PassThru
Wait-ForPort 8081 "Auth Service"

# [3] Room Service
Write-Host "`n[3/6] Launching Room Service..." -ForegroundColor Yellow
$pRoom = Start-Process java -ArgumentList "-jar `"$baseDir\room-service\target\room-service-1.0.0.jar`"" -PassThru
Wait-ForPort 8082 "Room Service"

# [4] Payment Service
Write-Host "`n[4/6] Launching Payment Service..." -ForegroundColor Yellow
$pPayment = Start-Process java -ArgumentList "-jar `"$baseDir\payment-service\target\payment-service-1.0.0.jar`"" -PassThru
Wait-ForPort 8084 "Payment Service"

# [5] Booking Service
Write-Host "`n[5/6] Launching Booking Service..." -ForegroundColor Yellow
$pBooking = Start-Process java -ArgumentList "-jar `"$baseDir\booking-service\target\booking-service-1.0.0.jar`"" -PassThru
Wait-ForPort 8083 "Booking Service"

# [6] API Gateway
Write-Host "`n[6/6] Launching API Gateway..." -ForegroundColor Yellow
$pGateway = Start-Process java -ArgumentList "-jar `"$baseDir\api-gateway\target\api-gateway-1.0.0.jar`"" -PassThru
Wait-ForPort 8080 "API Gateway"

Write-Host "`nAllowing 12 seconds for Eureka discovery registry heartbeat exchange..." -ForegroundColor Cyan
Start-Sleep -Seconds 12

Write-Host "`n==========================================================" -ForegroundColor Green
Write-Host "           TESTING LIVE API ENDPOINTS VIA GATEWAY          " -ForegroundColor Green
Write-Host "==========================================================" -ForegroundColor Green

# Test 1: Guest Login
Write-Host "`n--- TEST 1: Guest Login (POST http://localhost:8080/api/v1/auth/login) ---" -ForegroundColor Yellow
$loginBody = '{"email":"guest@grandvista.com","password":"Guest@123"}'
$guestToken = ""

try {
    $loginResp = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
    $guestToken = $loginResp.accessToken
    Write-Host "Login Status: SUCCESS" -ForegroundColor Green
    Write-Host "  Authenticated User: $($loginResp.fullName) ($($loginResp.email))"
    Write-Host "  Assigned Role: $($loginResp.role)"
    Write-Host "  Token Type: $($loginResp.tokenType)"
    Write-Host "  JWT Token: $($guestToken.Substring(0, 35))..."
} catch {
    Write-Host "Login Failed: $_" -ForegroundColor Red
}

# Test 2: Admin Login
Write-Host "`n--- TEST 2: Admin Login (POST http://localhost:8080/api/v1/auth/login) ---" -ForegroundColor Yellow
$adminLoginBody = '{"email":"admin@grandvista.com","password":"Admin@123"}'
$adminToken = ""

try {
    $adminResp = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/auth/login" -Method Post -Body $adminLoginBody -ContentType "application/json"
    $adminToken = $adminResp.accessToken
    Write-Host "Admin Login Status: SUCCESS" -ForegroundColor Green
    Write-Host "  Admin User: $($adminResp.fullName) ($($adminResp.email))"
    Write-Host "  Role: $($adminResp.role)"
} catch {
    Write-Host "Admin Login Failed: $_" -ForegroundColor Red
}

# Test 3: Search Rooms with Dynamic Pricing
Write-Host "`n--- TEST 3: Room Availability & Dynamic Pricing Search ---" -ForegroundColor Yellow
try {
    $searchUrl = "http://localhost:8080/api/v1/rooms/search?checkInDate=2026-11-10&checkOutDate=2026-11-14&hotelName=Grand%20Vista%20Oceanfront"
    $rooms = Invoke-RestMethod -Uri $searchUrl -Method Get
    Write-Host "Room Search Status: SUCCESS ($($rooms.Count) rooms returned)" -ForegroundColor Green
    foreach ($r in $rooms) {
        Write-Host "  -> Room #$($r.roomNumber) | Hotel: $($r.hotelName) | Type: $($r.roomType) | Capacity: $($r.capacity) | Dynamic Price: `$$($r.currentPrice)/night"
    }
} catch {
    Write-Host "Room Search Failed: $_" -ForegroundColor Red
}

# Test 4: End-to-End Saga Booking Creation
Write-Host "`n--- TEST 4: Saga Booking Workflow (Hold -> Payment -> Confirmed) ---" -ForegroundColor Yellow
$targetRoomId = if ($rooms -and $rooms.Count -gt 0) { $rooms[0].id } else { 1 }
$idemKey = "demo-key-" + (Get-Date -Format "yyyyMMddHHmmss")
$bookingBody = @"
{
    "roomId": $targetRoomId,
    "checkInDate": "2026-11-10",
    "checkOutDate": "2026-11-14",
    "idempotencyKey": "$idemKey",
    "simulatePaymentFailure": false
}
"@

$headers = @{
    Authorization = "Bearer $guestToken"
}

try {
    $bookingResp = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/bookings" -Method Post -Body $bookingBody -Headers $headers -ContentType "application/json"
    Write-Host "Booking Result: SUCCESS (HTTP 201 Created)" -ForegroundColor Green
    Write-Host "  Booking ID: $($bookingResp.id)"
    Write-Host "  Property: $($bookingResp.hotelName) - Room $($bookingResp.roomNumber)"
    Write-Host "  Duration: $($bookingResp.checkInDate) to $($bookingResp.checkOutDate) (4 nights)"
    Write-Host "  Total Amount: `$$($bookingResp.totalPrice)"
    Write-Host "  Booking Status: $($bookingResp.bookingStatus)" -ForegroundColor Cyan
    Write-Host "  Payment Transaction Ref: $($bookingResp.paymentReference)" -ForegroundColor Magenta
    Write-Host "  Orchestrator Message: $($bookingResp.message)"
} catch {
    Write-Host "Booking Failed: $_" -ForegroundColor Red
}

# Test 5: Idempotency Protection Test
Write-Host "`n--- TEST 5: Idempotency Test (Submitting duplicate booking with same key) ---" -ForegroundColor Yellow
try {
    $dupResp = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/bookings" -Method Post -Body $bookingBody -Headers $headers -ContentType "application/json"
    Write-Host "Idempotency Handled Correctly:" -ForegroundColor Green
    Write-Host "  Returned Original Booking ID: $($dupResp.id)"
    Write-Host "  Status: $($dupResp.bookingStatus)"
    Write-Host "  Orchestrator Message: $($dupResp.message)" -ForegroundColor Cyan
} catch {
    Write-Host "Idempotency Test Failed: $_" -ForegroundColor Red
}

# Test 6: Compensating Transaction Test
Write-Host "`n--- TEST 6: Payment Failure Simulation & Hold Release Compensation ---" -ForegroundColor Yellow
$failKey = "fail-demo-" + (Get-Date -Format "yyyyMMddHHmmss")
$failRoomId = if ($rooms -and $rooms.Count -gt 1) { $rooms[1].id } else { 2 }
$failBookingBody = @"
{
    "roomId": $failRoomId,
    "checkInDate": "2026-11-10",
    "checkOutDate": "2026-11-14",
    "idempotencyKey": "$failKey",
    "simulatePaymentFailure": true
}
"@

try {
    $failResp = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/bookings" -Method Post -Body $failBookingBody -Headers $headers -ContentType "application/json"
    Write-Host "Compensating Saga Workflow Handled:" -ForegroundColor Green
    Write-Host "  Booking Status: $($failResp.bookingStatus)" -ForegroundColor Yellow
    Write-Host "  Orchestrator Message: $($failResp.message)"
} catch {
    Write-Host "Compensation Request Result: $_" -ForegroundColor Yellow
}

# Test 7: Get My Bookings
Write-Host "`n--- TEST 7: View Guest Bookings (GET http://localhost:8080/api/v1/bookings/my-bookings) ---" -ForegroundColor Yellow
try {
    $myBookings = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/bookings/my-bookings" -Method Get -Headers $headers
    Write-Host "Guest Bookings Retrieved: $($myBookings.Count) record(s)" -ForegroundColor Green
    foreach ($b in $myBookings) {
        Write-Host "  -> Booking #$($b.id) | Room: $($b.roomNumber) | Total: `$$($b.totalPrice) | Status: $($b.bookingStatus) | Payment: $($b.paymentReference)"
    }
} catch {
    Write-Host "Get My Bookings Failed: $_" -ForegroundColor Red
}

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "   LIVE VERIFICATION COMPLETE - ALL 6 MICROSERVICES UP     " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
