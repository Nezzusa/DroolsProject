# Can We Date? — Drools Project

System ekspercki zrealizowany jako natywny **Drools Project** dla **Eclipse IDE**, **Java JDK 11** oraz **Drools Runtime 7.46** na podstawie diagramu *The Morning News — Can We Date?*.

## Architektura projektu

1. **Baza wiedzy (`src/main/resources/rules/canwedate.drl`)**
   - Wszystkie klasy/typy przedmiotowe (`RelationshipCategory`, `RelatedStatus`, `BloodStatus`, `RelationshipType`, `Situation`, `Verdict`) są zadeklarowane wyłącznie w pliku `.drl` (`declare`).
   - Wszystkie decyzje przedmiotowe znajdują się w części warunkowej reguł (`when`) — brak instrukcji warunkowych w sekcji `then` i brak mechanizmu `query`.
   - Rozwiązania końcowe są wyprowadzane regułami produkcji na podstawie kontekstu zebranego w pamięci roboczej.
2. **Zasoby zewnętrzne (`src/main/resources/data/resources.xml`, `src/main/resources/images/*.png`)**
   - Pełne treści pytań, opcji wyboru, napisów interfejsu oraz ścieżki do 19 grafik werdyktów są zdefiniowane w pliku XML poza kodem Javy i poza plikiem `.drl`.
3. **Warstwa interfejsu i uruchomienia (`src/main/java/com/canwedate/`)**
   - `Main.java` — inicjalizacja sesji Drools (`ksession-rules`) i obsługa ponownego uruchomienia dialogu.
   - `DialogGateway.java` / `DialogView.java` — interfejs Swing (`JRadioButton` dla wszystkich pytań, wyświetlanie graficznych werdyktów).
   - `ResourceRepository.java` — odczyt zasobów XML z użyciem wyłącznie standardowych bibliotek JDK 11 (brak dodatkowych zewnętrznych JAR-ów).

## Wymagania

- **Eclipse IDE** (z wtyczką Drools)
- **Java JDK 11**
- **Drools Runtime 7.46** (skonfigurowany w `Window -> Preferences -> Drools -> Installed Drools Runtimes`)

## Import i uruchomienie w Eclipse IDE

1. Rozpakuj archiwum (lub sklonuj repozytorium).
2. Wybierz `File -> Import... -> General -> Existing Projects into Workspace`.
3. Wskaż katalog `CanWeDate` i zatwierdź `Finish`.
4. Uruchom klasę `com.canwedate.Main` (`Run As -> Java Application`).
