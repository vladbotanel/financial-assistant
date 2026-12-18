# Asistent Financiar Personal - backend

Aplicatie distribuita pentru gestionarea finantelor personale: conturi, tranzactii, bugete lunare,
obiective de economisire, plati recurente, notificari in timp real si un asistent AI.

**Stack:** Java 17+ / Spring Boot 4 / Spring Data JPA (Hibernate) / MySQL / WebSocket (STOMP) / Ollama (AI local)

## Cum se porneste

1. MySQL pornit (serviciul `MySQL80`). Parola MySQL se pune in `src/main/resources/secret.properties`
   (copiaza `secret.properties.example`; fisierul nu se urca pe git). Baza `financial` se creeaza automat.
2. Ollama pornit, cu modelul descarcat: `ollama pull gemma3:1b`
3. Din IntelliJ: Run pe `FinancialAssistantApplication`, sau din terminal: `mvn spring-boot:run`
4. Serverul porneste pe **http://localhost:8083**

La prima pornire (baza goala) se creeaza automat un **utilizator demo** (id = 1) cu ~3 luni de istoric,
bugete, obiective si plati recurente. Se poate dezactiva cu `app.demo-data.enabled=false`.

## Autentificare si roluri

- Oricine isi face cont din pagina **Cont nou** (`POST /api/auth/register`) si intra din **Autentificare**
  (`POST /api/auth/login`). Parolele se salveaza criptate cu **BCrypt**.
- La login serverul da un **token** (valabil 7 zile, tabelul `auth_tokens`), trimis apoi la fiecare cerere in
  headerul `Authorization: Bearer <token>`. Fara token, orice endpoint raspunde **401**.
- Un **USER** vede si modifica doar datele lui: daca cere conturile / tranzactiile / bugetele altcuiva primeste **403**
  (`AuthInterceptor` verifica URL-ul si parametrii, `OwnershipBodyAdvice` verifica corpul JSON).
- **ADMIN** gestioneaza utilizatorii (pagina Utilizatori: lista, roluri, resetare parola, stergere). Ultimul
  administrator nu poate fi sters.
- WebSocket-ul cere si el tokenul la conectare, iar fiecare se poate abona doar la topic-urile lui.

Conturi la prima pornire (din `application.properties`, schimba parolele dupa):

| Cont | Email | Parola |
|---|---|---|
| Administrator (creat automat daca nu exista niciun admin) | `admin@financial.local` | `admin123` |
| Utilizatorii creati inainte de login (ex: Student Demo, `demo@financial.local`) | emailul lor | `parola123` |

## Teste

`mvn test` (ruleaza pe o baza H2 in memorie, nu atinge MySQL-ul). Sunt 36 de teste:
fluxurile principale cap-coada (`FinancialFlowIntegrationTest`), validarea cererilor HTTP si codurile de eroare
(`ApiValidationTest`, cu MockMvc), login / inregistrare / drepturi (`AuthTest`), conturile (`AccountServiceTest`)
si alegerea categoriei (`CategorizationServiceTest`).

Validari importante: textele au maxim 255 de caractere, sumele maxim 9.999.999.999.999,99 (cat incape in
`DECIMAL(15,2)`), lunile invalide intorc 400, iar orice incalcare a unei constrangeri din baza de date intoarce
409 cu un mesaj clar (niciodata 500).

## Cum acopera cerintele

| Cerinta | Implementare |
|---|---|
| **Min. 8 tabele, 3-4 coloane, relationate** | 11 tabele: `users`, `accounts`, `categories`, `transactions`, `transfers`, `budgets`, `savings_goals`, `goal_contributions`, `recurring_payments`, `notifications`, `auth_tokens` - toate legate prin chei straine (vezi diagrama de mai jos) |
| **Min. 12 endpoint-uri CRUD** | ~45 endpoint-uri CRUD pe toate entitatile (vezi lista) |
| **Min. 5 operatii complexe, min. 2 custom query** | 11 operatii complexe; 9 query-uri custom (JPQL cu `GROUP BY`, constructor expressions, SQL nativ, update/delete in masa) |
| **Server activ** | WebSocket STOMP (`/ws`): alerte de buget, plati, obiective + evenimente live de date; job programat (`@Scheduled`) zilnic pentru platile recurente |
| **AI** | Ollama local: categorizare automata a tranzactiilor, analiza lunara in limbaj natural, chat despre finantele utilizatorului |
| **Frontend (min. 10 functionalitati, 3 complexe)** | Vue 3 + Vuetify in `../frontend`: 12 pagini, din care 6 complexe (vezi `frontend/README.md`) |
| **Aplicatie mobila (min. 3 operatii)** | React Native + Expo in `../mobile`: 6 operatii (panou, cautare + stergere tranzactii, adaugare cu sugestie AI, bugete, chat cu asistentul AI, notificari) + notificari live prin WebSocket (vezi `mobile/README.md`) |
| **Consistenta** | Soldurile se modifica DOAR prin tranzactii / transferuri / contributii; stergerile anuleaza efectul; nu se poate sterge ce e folosit; validari (fonduri insuficiente, tipuri de categorii etc.) |

## Modelul de date

```
users 1───* accounts 1───* transactions *───1 categories *───1 users
  │            │  │              │
  │            │  └──* transfers (from/to)   └──*1 recurring_payments
  │            └──* goal_contributions *───1 savings_goals *───1 users
  ├──* budgets *───1 categories
  ├──* recurring_payments ──1 accounts, ──1 categories
  ├──* notifications
  └──* auth_tokens (sesiunile de login)
```

## Endpoint-uri

Toate sub `http://localhost:8083/api`. Listele cer `?userId=`. In afara de login / inregistrare, toate cer
headerul `Authorization: Bearer <token>`.

### Autentificare
| Endpoint | Ce face |
|---|---|
| `POST /auth/register` | cont nou (rol USER) + token |
| `POST /auth/login` | email + parola -> token |
| `GET /auth/me` | utilizatorul tokenului |
| `POST /auth/logout` | invalideaza tokenul |

### CRUD
| Resursa | Endpoint-uri |
|---|---|
| Utilizatori | `GET /users`, `POST /users`, `DELETE /users/{id}` (sterge in cascada toate datele) - doar ADMIN; `GET /users/{id}`, `PUT /users/{id}` - propriul profil sau ADMIN |
| Conturi | `GET /accounts?userId=&type=`, `GET /accounts/{id}`, `POST /accounts`, `PUT /accounts/{id}`, `DELETE /accounts/{id}` |
| Categorii | `GET /categories?userId=&type=`, `GET /categories/{id}`, `POST /categories`, `PUT /categories/{id}`, `DELETE /categories/{id}` |
| Tranzactii | `GET /transactions?userId=...filtre`, `GET /transactions/{id}`, `POST /transactions`, `PUT /transactions/{id}`, `DELETE /transactions/{id}` |
| Transferuri | `GET /transfers?userId=` sau `?accountId=`, `GET /transfers/{id}`, `POST /transfers`, `DELETE /transfers/{id}` |
| Bugete | `GET /budgets?userId=&year=&month=`, `GET /budgets/{id}`, `POST /budgets`, `PUT /budgets/{id}`, `DELETE /budgets/{id}` |
| Obiective | `GET /goals?userId=&status=`, `GET /goals/{id}`, `POST /goals`, `PUT /goals/{id}`, `DELETE /goals/{id}`, `GET /goals/{id}/contributions` |
| Plati recurente | `GET /recurring-payments?userId=`, `GET /recurring-payments/{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| Notificari | `GET /notifications?userId=&unreadOnly=`, `GET /notifications/unread-count`, `POST /notifications`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all`, `DELETE /notifications/{id}` |

### Operatii complexe
| Endpoint | Ce face |
|---|---|
| `POST /transactions` | actualizeaza soldul, alege categoria cu AI (`autoCategorize: true`), verifica bugetul si trimite alerta live la 80% / 100% |
| `GET /transactions?userId=&accountId=&categoryId=&type=&from=&to=&minAmount=&maxAmount=&q=&uncategorized=` | cautare cu filtre combinate (JPA Criteria) |
| `POST /transfers` | transfer atomic intre conturi (totul sau nimic) |
| `GET /budgets/status?userId=&year=&month=` | cheltuit / ramas / procent / stare pentru fiecare buget (**custom query**) |
| `POST /budgets/copy` | copiaza bugetele unei luni in alta |
| `POST /goals/{id}/contributions` | muta bani din cont in obiectiv, il marcheaza atins + notificare |
| `POST /recurring-payments/process?date=` | inregistreaza platile scadente, trimite remindere (si zilnic, automat) |
| `GET /recurring-payments/upcoming?userId=&days=` | platile care urmeaza (**custom query**) |
| `GET /reports/monthly?userId=&year=&month=` | raport lunar pe categorii, rata de economisire, comparatie cu luna trecuta (**custom query GROUP BY**) |
| `GET /reports/trend?userId=&months=` | venituri / cheltuieli pe ultimele N luni (**SQL nativ**) |
| `GET /reports/balance-history?userId=&from=&to=` | evolutia averii zi de zi |
| `GET /reports/dashboard?userId=` | tot ecranul principal intr-un singur apel |

### AI (Ollama)
| Endpoint | Ce face |
|---|---|
| `GET /ai/status` | Ollama e pornit? ce model? |
| `POST /ai/categorize` `{userId, description, amount, type}` | sugereaza categoria in 3 pasi: istoricul utilizatorului -> dictionar de cuvinte cheie -> model AI (vezi mai jos) |
| `GET /ai/insights?userId=&year=&month=` | observatii si sfaturi despre luna respectiva |
| `POST /ai/chat` `{userId, message, history}` | intrebari despre propriile finante; comenzi speciale `/usage` si `/summary` |

### Cum alege AI-ul categoria (`CategorizationService`)

Modelul local (gemma3:1b) e mic, asa ca AI-ul e ultimul pas, nu singurul:

1. **Istoric (`HISTORY`)** - daca utilizatorul a pus deja o tranzactie asemanatoare intr-o categorie aleasa de el
   (custom query `confirmedCategorizations`), o refolosim. Aplicatia "invata" din corecturile lui.
2. **Dictionar (`RULES`)** - comercianti si obiecte uzuale (Lidl, Bolt, pat, saltea, vopsea, tricou...), cu radacini
   de cuvant (`vops*` prinde vopsea / vopsele / vopsit). Daca se potrivesc mai multe categorii, castiga expresia mai
   specifica ("abonament telefon" -> Facturi, "telefon nou" -> Shopping).
3. **Model AI (`AI`)** - primeste categoriile cu o scurta explicatie ("Locuinta = mobila, renovare, orice obiect pentru
   casa") si exemple date ca mini-conversatie. Testat pe 18 descrieri necunoscute: 13 corecte (fata de 8 initial).

### Chat (`AiService.chat`)

- Intrebarile care nu sunt despre bani sunt refuzate direct din Java (lista de cuvinte financiare + categoriile
  utilizatorului), fara sa ajunga la model; continuarile scurte ("si de ce?") trec.
- Concluziile importante sunt calculate in Java si date gata facute modelului: TOTAL cheltuieli, categoria cu cele mai
  mari cheltuieli, rezumatul bugetelor (in limita / depasite) - ca modelul mic sa nu greseasca la aritmetica.

## Server activ - WebSocket

Endpoint STOMP: `ws://localhost:8083/ws`. Topicuri:

- `/topic/users/{userId}/notifications` - notificari (`BUDGET_WARNING`, `BUDGET_EXCEEDED`, `PAYMENT_DUE`, `PAYMENT_PROCESSED`, `PAYMENT_FAILED`, `GOAL_REACHED`, `INFO`)
- `/topic/users/{userId}/updates` - evenimente de date (`TRANSACTION_CREATED`, `ACCOUNT_UPDATED`, `GOAL_UPDATED`...) ca ecranele sa se reimprospateze singure

In Vue / React Native se foloseste biblioteca `@stomp/stompjs`.

**Demo la prezentare:** deschide aplicatia web si cea mobila in paralel, adauga o cheltuiala de pe telefon -
pe web apare imediat alerta de buget si dashboard-ul se actualizeaza.
