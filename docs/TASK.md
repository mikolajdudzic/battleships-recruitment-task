# Zadanie rekrutacyjne

## 📋 Kontekst

Użyj wybranego przez siebie agenta AI, do którego masz dostęp.

**Szacowany czas** to 2–4 godziny.

## 🎯 Gra w statki

Zaimplementuj grę w statki i własnego bota. Program powinien rozegrać lokalnie partię z udziałem tego bota.

Twój algorytm zagra w turnieju serie gier przeciwko naszemu botowi. Skopiujemy kod algorytmu do silnika turniejowego.

### Zasady gry

- Każdy gracz ma planszę 10 × 10. Współrzędne `(x,y)` oznaczają kolumnę i wiersz, od `(0,0)` w lewym górnym rogu do `(9,9)` w prawym dolnym.
- Flota każdego gracza obejmuje jeden statek 5-polowy, dwa 4-polowe, trzy 3-polowe i cztery 2-polowe.
- Pozycja statku wskazuje jego pierwsze pole. Statek zajmuje kolejne pola w prawo (`horizontal`) albo w dół (`vertical`).
- Cały statek musi mieścić się na planszy. Statki mogą stykać się rogami. Zabronione są wspólne krawędzie i nakładanie się statków.
- Pierwszego strzelającego wybiera losowanie. Po każdym poprawnym strzale, także po trafieniu lub zatopieniu, ruch przechodzi na drugiego gracza.
- Można strzelać w dowolne pole planszy przeciwnika, w które wcześniej nie oddano strzału. Dotyczy to również pól, o których można wywnioskować, że są puste.
- W czasie gry gracz poznaje położenie statku przeciwnika w chwili jego zatopienia. Gra kończy się po zatopieniu ostatniego statku przeciwnika.

## 🔧 Wymagania techniczne

### Język

Kotlin.

### Kontrakt turniejowy

Zaimplementuj interfejs `Bot` z pliku [Bot.kt](../src/main/kotlin/jd/mg/ships/tournament/api/Bot.kt). Zachowaj pakiet, nazwy i sygnatury publicznych typów z tego pliku. Klasa bota musi mieć publiczny konstruktor bez argumentów. W `README.md` podaj pełną nazwę klasy i wskaż pliki źródłowe potrzebne do jej uruchomienia.

- `placeShip` dostaje dotychczas zaakceptowane statki bota i listę rozmiarów, które pozostały do obsadzenia. Bot zwraca pozycję, kierunek i rozmiar jednego kolejnego statku.
- `chooseShot` dostaje pozycje, w które można oddać strzał. `onShotResult` przekazuje wynik poprawnego własnego strzału. Wynik `SUNK` zawiera dokładne położenie i rozmiar zatopionego statku.
- Turniej tworzy nową instancję bota na każdą partię. Po nieprawidłowym ruchu ten sam gracz ma kolejną próbę. Trzy kolejne nieprawidłowe ruchy albo przekroczenie limitu 500 ms na ruch oznaczają przegraną.

### Wyjście programu

Każde uruchomienie gry rozgrywa **jedną partię** i zapisuje plik `ships-game-yyyyMMdd-HHmmss.log` z perspektywy gracza 1. Każdy wiersz zaczyna się od godziny w formacie `HH:mm:ss.SSS`. Szczegóły zapisu pokazuje [log przykładowej partii](ships-game-20261119-195948.log).

- `place-ship` zapisuje rozmieszczenie statków gracza 1 przed pierwszym strzałem.
- `shot` zapisuje strzał gracza 1, a `enemy-shot` strzał przeciwnika. Wynik to `miss` (pudło), `hit` (trafienie) albo `sunk ship-size=X` (zatopienie statku o rozmiarze `X`).
- `game-over` zapisuje wynik gracza 1 (`win` albo `loss`), liczbę jego strzałów (`total-shots`) i liczbę strzałów przeciwnika (`enemy-total-shots`).
- `enemy-ship` ujawnia rozmieszczenie statków gracza 2 po `game-over`.

### Dodatkowe wymagania

1. **Jakość:** Kod powinien być produkcyjnej jakości
2. **README.md** z instrukcją uruchomienia programu i informacjami potrzebnymi do skopiowania bota.
3. **AI_USAGE.md** z krótkim opisem pracy z agentem.

### Używanie agentów AI

W krótkim `AI_USAGE.md` podaj nazwę agenta i jeden lub dwa przykłady tego, jak z nim pracujesz. Pokaż, jakie polecenie dostał agent, jak sprawdzasz wynik i co ostatecznie przyjmujesz lub zmieniasz. Na spotkaniu technicznym omówimy te przykłady i wprowadzimy zmianę w kodzie.

## 📦 Jak oddać zadanie

### Struktura projektu

```text
battleships/
├── README.md
├── AI_USAGE.md
├── src/
├── ships-game-[timestamp].log
└── build.gradle.kts
```

### Jak wysłać

- Preferujemy link do repozytorium na GitHubie lub GitLabie. Jeśli repozytorium jest prywatne, udostępnij je nam.
- Możesz również wysłać ZIP e-mailem.

## ❓ FAQ

### Co jeśli AI wygeneruje cały kod za mnie?

Możesz oddać taki kod.

### Czy mogę użyć zewnętrznych bibliotek?

Tak, w roli pomocniczej. Główna logika gry i strategia bota powinny znajdować się w oddawanym kodzie (kopia do naszego kodu powinna być mozliwa bez dodatkowych bibliotek).

### Co jeśli mam pytania podczas robienia zadania?

Napisz do nas e-mail. Chętnie odpowiemy na pytania dotyczące zadania.

Powodzenia!
