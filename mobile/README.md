# Asistent Financiar Personal - aplicatia mobila

**Stack:** React Native + Expo (SDK 58) + Expo Router (tab-uri) + AsyncStorage + @stomp/stompjs (WebSocket)

Foloseste acelasi backend ca aplicatia web (`financial-assistant`, portul 8083).

## Operatii (cerinta: minim 3)

| # | Ecran | Operatie | Endpoint-uri folosite |
|---|---|---|---|
| 1 | Acasa | Vizualizare sold total, venituri/cheltuieli luna curenta, conturi, bugete, plati urmatoare, tranzactii recente | `GET /api/reports/dashboard` |
| 2 | Tranzactii | Cautare (text + tip) si **stergere** tranzactie (soldul se corecteaza pe server) | `GET /api/transactions`, `DELETE /api/transactions/{id}` |
| 3 | Adauga | **Adaugare** tranzactie, cu **sugestie de categorie de la AI** | `POST /api/ai/categorize`, `POST /api/transactions` |
| 4 | Bugete | Situatia bugetelor pe luni, cu procent folosit si cat a ramas | `GET /api/budgets/status` |
| 5 | Asistent | **Chat cu asistentul AI** despre propriile finante (sugestii rapide, `/summary`, `/usage`, conversatia se pastreaza pe telefon) | `POST /api/ai/chat`, `GET /api/ai/status` |
| 6 | Notificari | Lista notificarilor, marcare ca citita / toate citite | `GET /api/notifications`, `PATCH .../read`, `PATCH .../read-all` |
| + | Live | Notificarile noi apar instant ca banner + badge pe tab, iar ecranele se reincarca singure cand se schimba datele (WebSocket STOMP) | `/ws`, `/topic/users/{id}/...` |
| + | Setari | Adresa serverului si utilizatorul curent (salvate pe telefon cu AsyncStorage) | `GET /api/users` |

## Cum se porneste

1. Porneste backend-ul (portul 8083) si MySQL.
2. In acest folder:
   ```
   npm install
   npx expo start
   ```

### Pe telefon (Expo Go)
1. Instaleaza **Expo Go** din Play Store / App Store.
2. Telefonul si calculatorul trebuie sa fie in **aceeasi retea Wi-Fi**.
3. Scaneaza codul QR afisat de `npx expo start` (pe Android din Expo Go, pe iPhone din aplicatia Camera).
4. Aplicatia se conecteaza automat la `http://<IP-ul calculatorului>:8083`. Daca nu merge,
   deschide Setari (rotita din dreapta sus) si scrie adresa manual, ex: `http://192.168.100.69:8083`.
5. Daca tot nu se conecteaza, Windows Firewall blocheaza portul 8083. Se deschide (o data, PowerShell ca Administrator):
   ```
   New-NetFirewallRule -DisplayName "Spring Boot 8083" -Direction Inbound -Protocol TCP -LocalPort 8083 -Action Allow -Profile Private
   ```

### In browser (fara telefon)
`npx expo start --web`, apoi apasa `w` sau deschide http://localhost:8081.
Pentru aspect de telefon: F12 in browser, apoi modul de dispozitiv mobil (Ctrl+Shift+M).

## Structura

```
src/
  app/              ecranele (Expo Router: fiecare fisier = o ruta)
    _layout.js      stiva principala + bannerul de notificari live
    (tabs)/         Acasa, Tranzactii, Adauga, Bugete, Asistent, Notificari
    setari.js       adresa serverului + alegerea utilizatorului
  lib/
    api.js          apelurile HTTP catre backend
    AppContext.js   starea globala: server, utilizator, conexiunea WebSocket, badge notificari
    format.js       culori, formatare bani si date
    dialogs.js      alerte/confirmari care merg si pe telefon si pe web
  components/       Card, Button, Chip, ProgressBar, LiveBanner, NeedsUser
```
