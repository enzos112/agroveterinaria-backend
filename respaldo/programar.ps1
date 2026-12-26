# Programa la copia todos los dias a la 1 p. m. y a las 8 p. m. Si la PC estaba apagada, la hace al encenderla.
$ErrorActionPreference = 'Stop'
$accion = New-ScheduledTaskAction -Execute 'powershell.exe' `
    -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$PSScriptRoot\respaldar.ps1`""
$horas = (New-ScheduledTaskTrigger -Daily -At '13:00'), (New-ScheduledTaskTrigger -Daily -At '20:00')
# Los reintentos dan tiempo a que Docker Desktop termine de abrir
$opciones = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
    -RestartCount 5 -RestartInterval (New-TimeSpan -Minutes 10) -ExecutionTimeLimit (New-TimeSpan -Minutes 10)
Register-ScheduledTask -TaskName 'Respaldo Agroveterinaria' -Action $accion -Trigger $horas -Settings $opciones -Force | Out-Null
'Respaldo programado: 1 p. m. y 8 p. m.'
