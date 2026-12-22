package Events;

import model.City;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class EventTest {

    @Mock
    private City city;

    private Event dummyEvent;
    private Event infiniteEvent;

    // Prepara gli eventi di prova con e senza durata.
    @BeforeEach
    void setUp() {
        // Creiamo una classe concreta fittizia con durata definita (5 tick)
        dummyEvent = new Event(5, city, 0) {
            {
                this.launchNumber = 10; // Inizializziamo launchNumber per il test
            }

            // Restituisce il tipo del primo evento di prova.
            @Override
            public EventType getType() {
                return null;
            }
        };

        // Creiamo una classe concreta fittizia senza durata definita
        infiniteEvent = new Event(city) {
            // Restituisce il tipo del secondo evento di prova.
            @Override
            public EventType getType() {
                return null;
            }
        };
    }

    // Verifica le condizioni di avvio di un evento.
    @Test
    void testCanStart() {
        // canStart() restituisce true se probability == launchNumber - 1[cite: 5]
        dummyEvent.setProbability(9);
        assertTrue(dummyEvent.canStart());

        dummyEvent.setProbability(5);
        assertFalse(dummyEvent.canStart());
    }

    // Verifica la conclusione di un evento con durata definita.
    @Test
    void testIsFinishedWithDuration() {
        // La durata impostata nel costruttore è 5[cite: 5]
        assertFalse(dummyEvent.isFinished(3));
        assertFalse(dummyEvent.isFinished(4));
        assertTrue(dummyEvent.isFinished(5));
        assertTrue(dummyEvent.isFinished(10));
    }

    // Verifica il comportamento della conclusione di un evento senza durata definita.
    @Test
    void testIsFinishedWithoutDuration() {
        // Se tickDuration è -1, l'evento non finisce in base ai tick[cite: 5]
        assertFalse(infiniteEvent.isFinished(100));
        assertFalse(infiniteEvent.isFinished(0));
    }
}