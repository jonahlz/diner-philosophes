$ErrorActionPreference = "Stop"
$url = "http://localhost:8090/events"

function Send-Event($id, $type, $clock) {

    $body = @{
        philosopherId = $id
        type = $type
        clock = $clock
    } | ConvertTo-Json

    Invoke-RestMethod -Method Post `
        -Uri $url `
        -ContentType "application/json" `
        -Body $body

    Write-Host "Philosophe $id : $type (clock=$clock)"
}

Write-Host "`n--- Envoi des premiers evenements ---"

Send-Event 1 "HUNGRY" 1
Send-Event 2 "HUNGRY" 1
Send-Event 3 "HUNGRY" 1
Send-Event 4 "HUNGRY" 1
Send-Event 5 "HUNGRY" 1

Send-Event 2 "EATING" 2
Send-Event 4 "EATING" 2
Send-Event 5 "EATING" 2

Send-Event 4 "DONE" 3

# Envoi volontairement dans le desordre
Send-Event 1 "DONE" 3

Write-Host "`nObserver le dashboard : http://localhost:8090"
Read-Host "Appuyez sur Entree pour envoyer l'evenement manquant"

# Reception de l'evenement retarde
Send-Event 1 "EATING" 2

Write-Host "`n--- Evenements recus par le moniteur ---"

Invoke-RestMethod -Method Get -Uri $url |
    Format-Table philosopherId, type, clock

Write-Host "`nFin de la demonstration"