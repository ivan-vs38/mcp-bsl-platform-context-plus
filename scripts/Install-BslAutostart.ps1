#requires -Version 5.1
#requires -Modules ScheduledTasks, NetTCPIP
<#
.SYNOPSIS
Registers a per-user BSL Platform Context Plus logon task and checks the local MCP endpoint.
.EXAMPLE
.\Install-BslAutostart.ps1 -PlatformPath 'C:\Program Files\1cv8\8.3.27.2214\bin'
#>
[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)][string]$PlatformPath,
    [string]$JarPath,
    [string]$JavawPath,
    [ValidateRange(1,65535)][int]$Port = 18383,
    [ValidatePattern('^[a-zA-Z0-9_-]{1,48}$')][string]$Instance = 'bsl83'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$name = "BSLContextPlus-$Instance"
$user = [Security.Principal.WindowsIdentity]::GetCurrent()
$url = "http://127.0.0.1:$Port/mcp"

function Get-RequiredFile([string]$Path) {
    $file = Get-Item -LiteralPath $Path -ErrorAction Stop
    if ($file -isnot [IO.FileInfo]) { throw "Expected a file: $Path" }
    return $file
}

if (!$JarPath) { $JarPath = (Join-Path $PSScriptRoot 'mcp-bsl-platform-context-plus-0.4.0-beta.2.jar') }
$jar = Get-RequiredFile $JarPath
if ($jar.Extension -ne '.jar') { throw 'JarPath must point to a JAR file.' }
$dir = $jar.DirectoryName
$bin = (Get-RequiredFile (Join-Path $PlatformPath 'shcntx_ru.hbk')).DirectoryName
if (!$JavawPath) {
    $JavawPath = (Get-Command javaw.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
}
$javaw = Get-RequiredFile $JavawPath
if ($javaw.Name -ne 'javaw.exe') { throw 'Specify the path to javaw.exe.' }
$java = Get-RequiredFile (Join-Path $javaw.DirectoryName 'java.exe')
$version = & $java.FullName --version | Out-String
if ($LASTEXITCODE -ne 0 -or $version -notmatch '^(?:openjdk|java) (\d+)' -or [int]$Matches[1] -lt 17) {
    throw 'Java 17 or newer is required.'
}

$logs = Join-Path $dir 'logs'
$log = Join-Path $logs "$Instance-http.log"
$arguments = "-Xmx512m -Dfile.encoding=UTF-8 -Dserver.address=127.0.0.1 -DLOG_FILE=logs/$Instance-http.log " +
    ('-jar "{0}" --mode streamable-http --port {1} --platform-path "{2}"' -f $jar.Name, $Port, $bin)
$marker = "BSL Platform Context Plus | $($user.User.Value) | $Instance"
$task = Get-ScheduledTask -TaskPath '\' | Where-Object TaskName -EQ $name
if ($task) {
    $action = $task.Actions[0]
    if ($task.Description -ne $marker -or $task.Actions.Count -ne 1 -or
        $action.Execute -ne $javaw.FullName -or $action.WorkingDirectory -ne $dir -or
        $action.Arguments -cne $arguments -or $task.State -eq 'Disabled') {
        throw "Task $name already exists with different settings or is disabled. Review it in taskschd.msc."
    }
}
function Get-Listener {
    Get-NetTCPConnection -State Listen | Where-Object {
        $_.LocalPort -eq $Port -and $_.LocalAddress -in '127.0.0.1','0.0.0.0','::'
    }
}
if ((!$task -or $task.State -ne 'Running') -and (Get-Listener)) {
    throw "Port $Port is busy. Stop the manual server or choose another -Port."
}
if (!$PSCmdlet.ShouldProcess("$name ($url)", 'Register if absent, start and verify logon task')) { return }

[IO.Directory]::CreateDirectory($logs) | Out-Null
if (!$task) {
    $options = @{
        TaskName = $name
        TaskPath = '\'
        Description = $marker
        Action = New-ScheduledTaskAction -Execute $javaw.FullName -WorkingDirectory $dir -Argument $arguments
        Trigger = New-ScheduledTaskTrigger -AtLogOn -User $user.Name
        Principal = New-ScheduledTaskPrincipal -UserId $user.Name -LogonType Interactive -RunLevel Limited
        Settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -ExecutionTimeLimit ([TimeSpan]::Zero) `
            -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1)
    }
    Register-ScheduledTask @options | Out-Null
}
# No -Force. Existing tasks are never replaced, and IgnoreNew prevents duplicate starts.
Start-ScheduledTask -TaskPath '\' -TaskName $name
$deadline = [DateTime]::UtcNow.AddSeconds(45)
do {
    Start-Sleep -Seconds 1
    $listener = Get-Listener
    if ($listener) { break }
} while ([DateTime]::UtcNow -lt $deadline)
if (!$listener -or $listener.LocalAddress -ne '127.0.0.1' -or
    (Get-ScheduledTask -TaskPath '\' -TaskName $name).State -ne 'Running') {
    throw "Startup failed. Inspect $name in taskschd.msc and $log."
}
$process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
if ($process.ExecutablePath -ne $javaw.FullName -or !$process.CommandLine.EndsWith($arguments)) {
    throw "Unexpected process on port $Port."
}
$request = '{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}'
$response = Invoke-RestMethod -Uri $url -Method Post -ContentType 'application/json' `
    -Headers @{ Accept = 'application/json, text/event-stream' } -Body $request -TimeoutSec 15 -MaximumRedirection 0
if ('getIndexInfo' -notin $response.result.tools.name) { throw "Unexpected MCP response from $url" }
[pscustomobject]@{ Task = $name; Url = $url; ProcessId = $listener.OwningProcess; Tools = $response.result.tools.Count; Log = $log }
