# Asistent Financiar Personal - frontend

**Stack:** Vue 3 + Vite + Vuetify 3 + Vue Router + axios + @stomp/stompjs (WebSocket) + Chart.js

## Cum se porneste

1. Porneste intai backend-ul (`financial-assistant`, portul 8083).
2. In acest folder:
   ```
   npm install
   npm run dev
   ```
3. Deschide **http://localhost:5173**

Adresa backend-ului se poate schimba cu variabila `VITE_API_URL` (vezi `.env.example`).
Utilizatorul curent se alege din coltul dreapta-sus (nu exista login).

## Functionalitati (12, din care 6 complexe)

| # | Pagina | Ce face | Complexa? |
|---|---|---|---|
| 1 | Panou principal | Sold total, venituri/cheltuieli luna curenta, conturi, grafic pe 6 luni, bugete, plati urmatoare, obiective, tranzactii recente. Se actualizeaza singur prin WebSocket | **da** - agrega 5 surse de date, grafic, live |
| 2 | Tranzactii | Lista cu 9 filtre (text, tip, cont, categorie, interval de date, suma min/max, fara categorie), totaluri pe filtrare, adaugare/editare/stergere | **da** - cautare cu filtre multiple (JPA Specifications pe server) |
| 3 | Categorizare cu AI | In dialogul de tranzactie: butonul "Sugereaza" cere categoria de la server (reguli + model AI). Plus buton "Categorizeaza cu AI" pentru toate tranzactiile fara categorie | **da** - AI |
| 4 | Conturi | CRUD conturi (curent, economii, numerar, card de credit), sold total | |
| 5 | Transferuri | Transfer intre conturi cu verificare de fonduri, istoric, anulare (banii se intorc) | |
| 6 | Bugete | Bugete lunare pe categorii cu progres si stare (OK / peste 80% / depasit), grafic doughnut, copiere din luna anterioara | **da** - calcul pe server + copiere + alerte |
| 7 | Obiective de economisire | CRUD obiective, contributii din conturi, istoric contributii, calcul suma lunara necesara pana la termen | |
| 8 | Plati recurente | CRUD abonamente/facturi, activare/dezactivare, plati in urmatoarele 30 de zile, procesare manuala (si simulare pentru o data din viitor) | |
| 9 | Rapoarte | Raport lunar (venituri, cheltuieli, rata de economisire, comparatie cu luna trecuta), cheltuieli pe categorii, cele mai mari cheltuieli, evolutie pe 6/12 luni, sold pe 90 de zile | **da** - 3 grafice, query-uri custom |
| 10 | Asistent AI | Analiza lunii generata de AI + chat despre finantele utilizatorului, cu `/summary`, `/usage` si bara de context folosit | **da** - AI |
| 11 | Notificari | Lista, marcare citit / toate citite, stergere, memento manual. Notificarile noi apar instant (toast + clopotel) prin WebSocket | |
| 12 | Utilizatori | CRUD utilizatori, schimbarea utilizatorului curent | |

## Structura

```
src/
  api/          axios + cate un obiect per resursa (usersApi, transactionsApi, ...)
  composables/  session (utilizator curent), live (WebSocket STOMP), ui (toast, confirmare)
  components/   TransactionDialog, MonthPicker, StatCard
  views/        cate o pagina pentru fiecare functionalitate
  router.js     rutele + meniul lateral
```

## Demo pentru prezentare

1. Deschide Panou principal intr-un tab si Tranzactii in altul.
2. In Tranzactii adauga o cheltuiala de ~260 RON, descriere "Cina la Trattoria", apasa **Sugereaza** (AI alege Restaurante), salveaza.
3. Apare instant notificarea "Aproape de limita: Restaurante", iar panoul principal din celalalt tab se actualizeaza singur.
