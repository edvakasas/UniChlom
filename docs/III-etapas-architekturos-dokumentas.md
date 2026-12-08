# Architektūros dokumentas

**Projektas**  Autoserviso sąmatų skaičiuoklė – SaaS sistema mažiems autoservisams. Meistras įveda automobilio klasę, darbus ir detales, o sistema pagal to serviso kainoraštį ir nuolaidų taisykles apskaičiuoja remonto sąmatą (darbai, detalės, nuolaidos, PVM) ir patikrina, ar neviršyta kliento kainos riba. Kiekvienas servisas (klientas, organizacija) mato tik savo kainoraštį, sąmatas ir nustatymus.

Autorius: Edvin Gladkich, PRIf-24-2. I etapo dokumentas: [I-etapas-projektavimo-dokumentas.md](I-etapas-projektavimo-dokumentas.md).

## Projektavimas galutinėje sistemoje

**Naudotojo veiksmas**  Prisijungęs „Autoservisas Alfa“ meistras (`alfa.meistras`) sukuria sąmatą: VISUREIGIS, nuolatinis klientas, darbai D01, D02, D05, detalės 30,00 € × 1 ir 45,00 € × 2, kainos riba 250 €. Sistema iš prisijungimo nustato servisą „Alfa“, paima **šio serviso nustatymuose įjungtas nuolaidų taisykles** (III etapo kliento konfigūracija) ir perduoda jas pagrindiniam moduliui. Su numatytais nustatymais (akcija + nuolatinio kliento nuolaida) rezultatas – **326,22 €**, būsena `LAUKIA_PATVIRTINIMO`, riba viršyta 76,22 €. Kai „Alfa“ vadovas nustatymuose įjungia „Didelio užsakymo nuolaidą“, tas pats užsakymas kainuoja **319,44 €**, o „Beta“ servise niekas nepasikeičia.

### Sistemos schema

```mermaid
flowchart LR
    N["Meistras<br/>(naršyklė / curl)"] -- "POST /api/estimates<br/>Authorization: Basic + JSON užsakymas" --> F["SecurityConfig<br/>(Spring Security)"]
    F -- "WorkshopUser<br/>(servisas = alfa, rolė)" --> C["EstimateController"]
    C -- "workshopId iš prisijungimo<br/>+ EstimateRequest" --> S["EstimateService.create"]
    S -- "SELECT workshop, work_item<br/>WHERE tenant_id = alfa" --> D[("PostgreSQL<br/>(H2 testuose)")]
    D -- "kainoraštis + discount_rules<br/>= promotion, regularCustomer" --> S
    S -- "PriceList + tik įjungtos<br/>DiscountRule" --> M["EstimateCalculator<br/>(pagrindinis modulis)<br/>R1–R8; R4: max nuolaida"]
    M -- "Estimate 326,22 €<br/>LAUKIA_PATVIRTINIMO" --> S
    S -- "INSERT estimate (tenant_id = alfa)" --> D
    S -- "201 + sąmata" --> N
```

Sprendimą lemianti vieta: `EstimateService.create` parenka taisykles pagal serviso nustatymą, o `EstimateCalculator` (R4) iš jų pasiūlymų paima didžiausią nuolaidą.

| Komponentas schemoje | Atsakomybė šiame scenarijuje | Vieta galutiniame kode |
| --- | --- | --- |
| SecurityConfig | Patikrina vardą ir slaptažodį (BCrypt), sesijos nekuria, neprisijungusiam grąžina 401, ne vadovui keičiant nustatymus – 403 | [`security/SecurityConfig.java`](../src/main/java/lt/samata/security/SecurityConfig.java) `securityFilterChain`, `userDetailsService` |
| WorkshopUser | Prisijungęs naudotojas su jo servisu (`tenant_id`) ir role | [`security/WorkshopUser.java`](../src/main/java/lt/samata/security/WorkshopUser.java) |
| EstimateController | Paima serviso ID **tik** iš `@AuthenticationPrincipal`, užklausos antraščių ar laukų neskaito | [`web/EstimateController.java`](../src/main/java/lt/samata/web/EstimateController.java) `create` |
| EstimateService | Įkelia serviso kainoraštį ir nustatymą `discount_rules`, sukuria skaičiuoklę su įjungtomis taisyklėmis, išsaugo sąmatą su `tenant_id` | [`service/EstimateService.java`](../src/main/java/lt/samata/service/EstimateService.java) `create` (51–59 eil.) |
| Taisyklių registras | Visos sistemos siūlomos nuolaidų taisyklės pagal vardą: `promotion`, `regularCustomer`, `largeOrder` | [`EstimateApplication.java`](../src/main/java/lt/samata/EstimateApplication.java) `@Bean("...")` |
| EstimateCalculator | Grynas Java modulis: R1–R8, iš taisyklių pasiūlymų parenka didžiausią (R4); nežino, kokios taisyklės egzistuoja | [`domain/EstimateCalculator.java`](../src/main/java/lt/samata/domain/EstimateCalculator.java) `calculate`, `laborLine` |
| Duomenų saugykla | `workshop` (kainos, `discount_rules`), `work_item`, `estimate`, `app_user`; visur `tenant_id` | [`persistence/`](../src/main/java/lt/samata/persistence), [`data.sql`](../src/main/resources/data.sql) |

**Pasirinkimas ir jo pagrindimas**  Svarbiausias sprendimas – **strategijos šablonas** nuolaidoms ir priklausomybės nukreipimas (DIP): `EstimateCalculator` priklauso tik nuo sąsajos [`DiscountRule`](../src/main/java/lt/samata/domain/discount/DiscountRule.java) ir gauna taisyklių sąrašą per konstruktorių. Taisyklių pasirinkimas perkeltas į sluoksnį, kuris žino apie servisą ([`EstimateService.create`](../src/main/java/lt/samata/service/EstimateService.java), 54–55 eil.): `workshop.getDiscountRules()` → vardai → `DiscountRule` objektai. Išspręstos dvi problemos: (1) **atviras-uždaras principas (OCP)** – nauja nuolaida yra nauja klasė, o ne `if` skaičiuoklėje (įrodyta 4.1 bandymu žemiau); (2) **kliento konfigūracija** – skirtingi servisai naudoja skirtingą taisyklių rinkinį be jokio `if (servisas == ...)` kode. Pagrindinis modulis neturi Spring ar duomenų bazės priklausomybių, todėl kiekviena taisyklė testuojama tiesiogiai ([`EstimateCalculatorTest`](../src/test/java/lt/samata/domain/EstimateCalculatorTest.java)). Kaina – viena papildoma abstrakcija ir skaičiuoklės objektas kuriamas kiekvienai užklausai (pigu: jis neturi būsenos).

**Nedidelis pakeitimas ir testas**  Dabar „Didelio užsakymo nuolaida“ taikoma nuo **3,0 h** imtinai (`>= 0`, [`LargeOrderDiscount.java`](../src/main/java/lt/samata/domain/discount/LargeOrderDiscount.java)). Jei servisas norėtų, kad riba būtų griežta (tik **daugiau nei** 3,0 h), keisčiau tik šios klasės palyginimą į `> 0` – skaičiuoklė ir kitos taisyklės nesikeičia. Testas `LargeOrderDiscountTest`: taisyklė kviečiama tiesiogiai su `DiscountContext`, kuriame `totalBilledHours = 3.0`, ir antrą kartą su `3.1`. Laukiamas rezultatas po pakeitimo: su 3,0 h – „netinka“ (`Optional.empty()`), su 3,1 h – 10 %. Esami testai [`LargeOrderDiscountTest`](../src/test/java/lt/samata/domain/discount/LargeOrderDiscountTest.java) (3,4 h → 319,44 €; 2,7 h → 99,60 € darbai) ir toliau turi praeiti, nes jų sumos nuo ribos nepriklauso.

## Pagrindinis kokybės atributas

**Atributas ir įgyvendintas sprendimas**  **Palaikomumas (keičiamumas)** – I etapo 4.1 scenarijus. Servisų akcijos ir nuolaidos keičiasi dažnai; jei kiekviena nauja nuolaida reikalautų keisti skaičiavimą, kiltų rizika sugadinti jau veikiančias sumas. Sprendimas: kiekviena nuolaida – atskira `DiscountRule` klasė; skaičiuoklė tik parenka didžiausią (R4); taisyklė įjungiama ją užregistravus `EstimateApplication` ir įtraukus į serviso nustatymą.

**Pakartojamas bandymas**  Pridedama nauja taisyklė „Didelio užsakymo nuolaida“ (≥ 3,0 h → 10 % kiekvienai darbo eilutei) **atskiru komitu** `f77bd1b`. Aplinka: JDK 21+, Maven 3.9+. Komandos projekto aplanke:

```
git diff --stat 9e4d6c5 f77bd1b
mvn test
```

Veikiančioje sistemoje (po `docker compose up --build`): vadovas įjungia taisyklę ir meistras sukuria pagrindinio scenarijaus sąmatą:

```
curl -X PUT localhost:8080/api/settings -u alfa.vadovas:demo123 -H "Content-Type: application/json" -d "{\"discountRules\":[\"promotion\",\"regularCustomer\",\"largeOrder\"]}"
curl -X POST localhost:8080/api/estimates -u alfa.meistras:demo123 -H "Content-Type: application/json" -d @demo/1-virs-ribos.json
```

| Sėkmės kriterijus | Faktinis rezultatas | Išvada ir įrodymas |
| --- | --- | --- |
| Pakeisti / sukurti tik 3 failai: nauja taisyklės klasė, jos testai, registracija konfigūracijoje. `EstimateCalculator` ir esamos taisyklės nekeičiamos. | `git diff --stat 9e4d6c5 f77bd1b`: `EstimateApplication.java` (+6), `LargeOrderDiscount.java` (+25), `LargeOrderDiscountTest.java` (+69); 3 failai, 100 eilučių pridėta, 0 ištrinta. | **Pasiekta.** Skaičiuoklė, `PromotionDiscount`, `RegularCustomerDiscount` neliesti. Komitas `f77bd1b` GitHub istorijoje. |
| Visi ankstesni testai praeina nepakeisti. | 13 ankstesnių testų praeina; jų failai komite nekeisti. | **Pasiekta.** GitHub Actions `build` (testų žurnalas), `mvn test`. |
| (a) 3,4 h užsakymas → D01 28,80 €, D02 72,00 €, D05 19,20 €, iš viso **319,44 €**. | `LargeOrderDiscountTest.atLeastThreeHours_...` – praeina; veikiančioje sistemoje (Docker + PostgreSQL) atsakymas `"total":319.44`. | **Pasiekta.** Testas ir CI žingsnis „Demo against the containers“ (`grep '"total":319.44'`). |
| (b) LENGVASIS, 2,7 h < 3,0 h → 10 % netaikoma, darbai **99,60 €**. | `LargeOrderDiscountTest.underThreeHours_...` – praeina. | **Pasiekta.** |

Išjungus taisyklę nustatymuose, tas pats užsakymas vėl kainuoja 326,22 € – taisyklė nekeičia kitų servisų ir kitų taisyklių elgesio.

## SaaS veikimas ir paleidimas

**Prisijungimas ir klientų izoliacija**  Prisijungimas – HTTP Basic, slaptažodžiai saugomi tik BCrypt maišos pavidalu (`app_user.password_hash`). Serviso ID imamas iš prisijungusio naudotojo ([`EstimateController`](../src/main/java/lt/samata/web/EstimateController.java), `@AuthenticationPrincipal WorkshopUser`); II etapo antraštė `X-Tenant-Id` nebeskaitoma. Teisė skaityti / keisti įrašą tikrinama užklausoje į DB: [`EstimateService.findEstimate`](../src/main/java/lt/samata/service/EstimateService.java) → `findByIdAndWorkshopId(id, workshopId)`; saugyklos neturi metodo „rasti pagal ID“ be serviso ID. Rezultatas ([`TenantIsolationTest`](../src/test/java/lt/samata/web/TenantIsolationTest.java)): „Alfa“ naudotojas, nurodęs „Beta“ sąmatos ID, gauna **404 „Sąmata nerasta“** ir skaitant, ir tvirtinant (keičiant); „Beta“ sąmatos būsena lieka `LAUKIA_PATVIRTINIMO`. Net nusiuntęs `X-Tenant-Id: beta`, „Alfa“ naudotojas mato tik savo sąmatas.

**Rolės**  Veiksmas – serviso nustatymų keitimas (`PUT /api/settings`). Rolė tikrinama [`SecurityConfig`](../src/main/java/lt/samata/security/SecurityConfig.java) (`.requestMatchers(HttpMethod.PUT, "/api/settings").hasRole("OWNER")`). Su `alfa.vadovas` (OWNER) – **200**, nustatymas išsaugotas; su `alfa.meistras` (MECHANIC) – **403 „Šiam veiksmui reikia serviso vadovo (OWNER) teisių“**, nustatymas nepakeistas. Įrodymas: [`SecurityTest.mechanicCannotChangeSettings_ownerCan`](../src/test/java/lt/samata/web/SecurityTest.java) ir CI žingsnis su konteineriais.

**Kliento konfigūracija**  Nustatymas – serviso taikomų nuolaidų taisyklių sąrašas (`workshop.discount_rules`). „Alfa“ vadovas išjungia nuolatinio kliento nuolaidą (`{"discountRules":["promotion"]}`). Tas pats „Alfa“ užsakymas: prieš – **326,22 €**, po – **332,99 €** (D01 32,00 + D02 80,00 + D05 19,20 + detalės 144,00 + PVM). „Beta“ nuolatiniam klientui ir toliau taikoma 10 %, „Beta“ nustatymuose lieka abi taisyklės. Įrodymas: [`WorkshopSettingsTest.alfaSwitchesOffRegularCustomerDiscount_onlyAlfaIsAffected`](../src/test/java/lt/samata/web/WorkshopSettingsTest.java). Tą patį galima padaryti formoje (skiltis „Serviso nustatymai“).

**API užklausa**  `POST /api/estimates`: naudotojas ir jo servisas gaunami iš kiekvienos užklausos `Authorization` antraštės (patikrinama DB lentelėje `app_user`), kainoraštis ir nustatymai – iš DB (`workshop`, `work_item`), užsakymas – iš užklausos JSON; rezultatas įrašomas į DB (`estimate`). Serveris sesijos nekuria (`SessionCreationPolicy.STATELESS`, nėra `Set-Cookie`), CSRF išjungtas, nes nėra slapukų; skaičiuoklė kuriama kiekvienai užklausai ir būsenos neturi. Todėl bet kuris kitas serverio procesas su ta pačia DB atsakytų taip pat. Įrodymai: [`SecurityTest.apiIsStateless_...`](../src/test/java/lt/samata/web/SecurityTest.java) (nėra sesijos, kita užklausa be prisijungimo → 401) ir CI žingsnis „Data survives an app restart“ – perkrovus programos konteinerį sąmata išlieka ir prisijungimas veikia be jokios atkurtos būsenos.

**Vietinis paleidimas**  Viena komanda iš README: **`docker compose up --build`**. Paruošimas (Docker Desktop įdiegimas) aprašytas [README](../README.md#run-with-docker-stage-iii). [`docker-compose.yml`](../docker-compose.yml) paleidžia du konteinerius: `db` (PostgreSQL 16, duomenys tome `db-data`) ir `app` ([`Dockerfile`](../Dockerfile): Maven surinkimas → JRE 21). Programa konfigūraciją gauna iš aplinkos kintamųjų: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_SQL_INIT_MODE`; vartotojas, slaptažodis ir prievadas keičiami `DB_USER`, `DB_PASSWORD`, `PORT` kintamaisiais (arba `.env` faile). Tas pats paleidimas automatiškai tikrinamas GitHub Actions darbe `docker-compose`.

## Architektūros dokumentas ir AI

### Kas pasikeitė nuo I etapo ir kodėl

| I etapo planas | Galutinis sprendimas | Pakeitimo priežastis ir pasekmė |
| --- | --- | --- |
| Failinė H2 duomenų bazė | PostgreSQL konteineryje (`docker compose`); H2 atmintyje lieka `mvn spring-boot:run` ir testams | III etapui reikia konteinerių ir duomenų, kurie išlieka perkrovus. `data.sql` perrašytas taip, kad įterptų tik trūkstamas eilutes – tas pats failas tinka abiem DB. |
| Servisas nustatomas iš antraštės (II etapas) | Servisas – iš prisijungusio naudotojo; antraštė ignoruojama | Kaip ir planuota I etapo 4.2 skyriuje: antraštę galėjo pakeisti bet kas. Dabar izoliacija nepriklauso nuo kliento siunčiamų duomenų. |
| Vienas skaičiuoklės objektas su fiksuotu taisyklių sąrašu | Taisyklės registruojamos pagal vardą; kiekvienas servisas nustatymuose pasirenka savo rinkinį | I etape parašyta „kurias taisykles naudoja servisas, nurodoma konfigūracijoje“ – tai įgyvendinta kaip kliento nustatymas. Pasekmė: įjungus „Didelio užsakymo nuolaidą“ pakinta tik to serviso sumos, o esami testai lieka nepakeisti. |
| Rolės nebuvo detalizuotos | Dvi rolės: OWNER (vadovas) ir MECHANIC (meistras) | Mažiausias rinkinys, kurio reikia kriterijui: nustatymus keičia tik vadovas. |
| Sąmatos detalės kaip `@Lob` | Tekstinis stulpelis (`varchar(20000)`) | PostgreSQL `@Lob` virsta OID objektu; paprastas tekstas veikia vienodai H2 ir PostgreSQL. |

Pradiniai sprendimai, kurie pasiteisino: grynas Java pagrindinis modulis (III etape nepakeistas nė vienas jo failas), `tenant_id` kiekviename įraše ir saugyklos be `findById` (prisijungimui pridėti pakako pakeisti, iš kur valdiklis ima serviso ID).

### AI panaudojimas

| Įrankis ir užduotis | Kas sugeneruota ir panaudota | Ką atmetėte ar perrašėte ir kodėl | Kaip patikrinote |
| --- | --- | --- | --- |
| Claude (Anthropic) – kodo rašymas: Spring Security, nustatymai, Docker | Pasiūlyta `SecurityConfig`, `WorkshopUser`, nustatymų API, `Dockerfile`, `docker-compose.yml`; naudota po peržiūros | Atmestas variantas įjungti „Didelio užsakymo nuolaidą“ visiems servisams iškart – tai keistų esamo API testo sumą (326,22 € → 319,44 €), todėl taisyklė įjungiama tik serviso nustatyme. Atmestas `@Lob` PostgreSQL'ui. | `mvn test` (15 testų), GitHub Actions su konteineriais, rankinis bandymas formoje |
| Claude – testai | Pasiūlyti `SecurityTest`, `WorkshopSettingsTest`, `LargeOrderDiscountTest`, perrašytas `TenantIsolationTest` pagal I etapo 4.2 scenarijų | Laukiamos sumos (319,44 €, 99,60 €, 332,99 €) patikrintos ranka pagal I etapo dokumentą, ne perimtos iš AI | Testai praeina; sumos sutampa su I etapo dokumento skaičiavimais |
| Visual Studio Code Copilot – projekto atnaujinimas | Siūlė pereiti į Java 25, pridėti „actuator“ ir taisyti I etapo dokumentą | Visi pakeitimai atmesti (`git checkout`), nes nukrypo nuo pasirašyto I etapo projekto | Testai po atmetimo praeina |
| Claude – dokumentacija | README ir šio dokumento juodraštis | Faktai (komitai, testų rezultatai) patikrinti pagal `git` ir CI žurnalą | Peržiūra |

**AI kaip sistemos funkcija**  Pagrindinis modulis AI nenaudoja: visos sumos skaičiuojamos deterministinėmis taisyklėmis R1–R8.

## Papildomų balų įrodymai

**Antras kokybės atributas – saugumas (servisų duomenų atskyrimas, I etapo 4.2).**

*Tikslas:* vieno serviso naudotojas negali perskaityti, panaudoti ar pakeisti kito serviso duomenų, net jei užklausoje nurodo kito serviso įrašo ID ar seną `X-Tenant-Id` antraštę; be prisijungimo API neatsako.

*Pakartojamas bandymas:* `mvn test -Dtest=TenantIsolationTest,SecurityTest`. Testas naudoja atskirą tuščią DB (`jdbc:h2:mem:isolation-test`), sukuria po 3 sąmatas „Alfa“ ir „Beta“ servisuose, tada „Alfa“ naudotojo vardu bando (1) gauti „Beta“ sąmatą, (2) skaičiuoti su „Beta“ darbo kodu B03, (3) patvirtinti „Beta“ sąmatą.

| Sėkmės kriterijus | Faktinis rezultatas | Išvada ir įrodymas |
| --- | --- | --- |
| (1) ir (3) → 404, „Beta“ duomenys nepasikeičia | 404 „Sąmata nerasta: N“; „Beta“ sąmata lieka `LAUKIA_PATVIRTINIMO` | **Pasiekta.** [`TenantIsolationTest.scenario42_...`](../src/test/java/lt/samata/web/TenantIsolationTest.java) |
| (2) → klaida „Nežinomas darbo kodas“ | 400 „Nežinomas darbo kodas: B03“ | **Pasiekta.** Tas pats testas |
| Sąmatų sąrašas „Alfa“ kontekste – lygiai 3 įrašai | 3 įrašai, būtent „Alfa“ sukurti ID | **Pasiekta.** Tas pats testas |
| Antraštė `X-Tenant-Id: beta` nieko nekeičia | „Beta“ sąmata → 404, sąraše jos nėra | **Pasiekta.** `TenantIsolationTest.workshopComesFromLogin_notFromRequestHeader` |
| Be prisijungimo ar su blogu slaptažodžiu → 401 | 401 „Neprisijungta arba neteisingas slaptažodis“ | **Pasiekta.** `SecurityTest.withoutLogin_...`, CI žingsnis tikrina 401 |

I etape nurodytas ribojimas („antraštę gali pakeisti bet kas, tikra apsauga atsiras tik su prisijungimu“) panaikintas.
