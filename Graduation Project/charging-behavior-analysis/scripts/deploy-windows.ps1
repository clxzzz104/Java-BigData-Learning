# 新能源汽车充电行为时序数据分析系统 - Windows部署脚本
# 在Windows PowerShell中执行

param(
    [string]$MasterIP = "192.168.254.130",
    [string]$User = "hadoop",
    [string]$Password = ""
)

$ErrorActionPreference = "Stop"

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "新能源汽车充电行为时序数据分析系统" -ForegroundColor Cyan
Write-Host "Windows部署脚本" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

# 项目路径
$ProjectPath = Split-Path -Parent $PSScriptRoot
$TargetPath = Join-Path $ProjectPath "target"
$ScriptsPath = Join-Path $ProjectPath "scripts"
$ResourcesPath = Join-Path $ProjectPath "src\main\resources"

$JarFile = Join-Path $TargetPath "charging-behavior-analysis-1.0.0.jar"
$ConfigFile = Join-Path $ResourcesPath "application-cluster.yml"
$HiveInitScript = Join-Path $ScriptsPath "hive-init.sql"
$DeployScript = Join-Path $ScriptsPath "deploy-cluster.sh"

Write-Host ""
Write-Host "配置信息:" -ForegroundColor Yellow
Write-Host "  Master IP: $MasterIP"
Write-Host "  User: $User"
Write-Host "  Project Path: $ProjectPath"
Write-Host ""

# 检查文件是否存在
Write-Host "[1/5] 检查文件..." -ForegroundColor Green

if (-not (Test-Path $JarFile)) {
    Write-Host "JAR文件不存在，开始编译..." -ForegroundColor Yellow
    Set-Location $ProjectPath
    mvn clean package -DskipTests
    if (-not (Test-Path $JarFile)) {
        Write-Host "编译失败!" -ForegroundColor Red
        exit 1
    }
}

$filesToCheck = @(
    @{Name="JAR"; Path=$JarFile},
    @{Name="配置文件"; Path=$ConfigFile},
    @{Name="Hive脚本"; Path=$HiveInitScript},
    @{Name="部署脚本"; Path=$DeployScript}
)

foreach ($file in $filesToCheck) {
    if (Test-Path $file.Path) {
        Write-Host "  ✓ $($file.Name): $($file.Path)" -ForegroundColor Green
    } else {
        Write-Host "  ✗ $($file.Name) 不存在: $($file.Path)" -ForegroundColor Red
        exit 1
    }
}

# 创建远程目录
Write-Host ""
Write-Host "[2/5] 创建远程目录..." -ForegroundColor Green

$remoteCommands = @(
    "mkdir -p /opt/charging-behavior-analysis/{scripts,logs}",
    "mkdir -p /var/log/charging-behavior-analysis"
)

foreach ($cmd in $remoteCommands) {
    Write-Host "  执行: $cmd"
    ssh ${User}@${MasterIP} $cmd
}

# 上传文件
Write-Host ""
Write-Host "[3/5] 上传文件..." -ForegroundColor Green

$uploads = @(
    @{Local=$JarFile; Remote="/opt/charging-behavior-analysis/"},
    @{Local=$ConfigFile; Remote="/opt/charging-behavior-analysis/application.yml"},
    @{Local=$HiveInitScript; Remote="/opt/charging-behavior-analysis/scripts/"},
    @{Local=$DeployScript; Remote="/opt/charging-behavior-analysis/scripts/"}
)

foreach ($upload in $uploads) {
    $localFile = $upload.Local
    $remotePath = $upload.Remote
    Write-Host "  上传: $localFile -> ${User}@${MasterIP}:$remotePath"
    scp $localFile "${User}@${MasterIP}:$remotePath"
}

# 设置权限
Write-Host ""
Write-Host "[4/5] 设置权限..." -ForegroundColor Green

ssh ${User}@${MasterIP} "chmod +x /opt/charging-behavior-analysis/scripts/*.sh"

# 执行部署脚本
Write-Host ""
Write-Host "[5/5] 执行部署脚本..." -ForegroundColor Green

Write-Host "请手动在master节点执行以下命令:" -ForegroundColor Yellow
Write-Host ""
Write-Host "  ssh ${User}@${MasterIP}" -ForegroundColor White
Write-Host "  cd /opt/charging-behavior-analysis/scripts" -ForegroundColor White
Write-Host "  ./deploy-cluster.sh" -ForegroundColor White
Write-Host ""

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "文件上传完成!" -ForegroundColor Green
Write-Host ""
Write-Host "下一步操作:" -ForegroundColor Yellow
Write-Host "1. SSH连接到master节点: ssh ${User}@${MasterIP}"
Write-Host "2. 执行部署脚本: cd /opt/charging-behavior-analysis/scripts && ./deploy-cluster.sh"
Write-Host "3. 启动应用: /opt/charging-behavior-analysis/start-app.sh"
Write-Host ""
Write-Host "访问地址: http://${MasterIP}:8080" -ForegroundColor Green
Write-Host "==========================================" -ForegroundColor Cyan