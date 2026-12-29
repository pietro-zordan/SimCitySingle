package progress;

import Events.EventType;
import controller.Controller;
import model.ConstructionType;
import model.ConstructionCompany;
import model.CriminalActivity;
import model.FreemasonryChoice;
import model.Grid;
import model.PowerPlant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import policies.PolicyType;
import policies.StandardPolicy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProgressManagerTest {

    private ProgressManager progressManager;

    // Cartella temporanea eliminata automaticamente al termine dei test.
    @TempDir
    Path tempDirectory;

    // Prepara gli oggetti necessari per ciascun test di salvataggio.
    @BeforeEach
    void setUp() {
        progressManager = new ProgressManager();
    }

    @Test
    void seaMonsterSettingBelongsOnlyToTheSavedCity() throws IOException
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), 3000, 0, 0);
        assertFalse(game.isSeaMonsterDisabled());
        game.setSeaMonsterDisabled(true);
        String path = tempDirectory.resolve("monster.json").toString();
        progressManager.saveGame(game, path);
        Controller loaded = progressManager.loadGame(path);
        assertTrue(loaded.isSeaMonsterDisabled());

        loaded.setSeaMonsterDisabled(false);
        progressManager.saveGame(loaded, path);
        assertFalse(progressManager.loadGame(path).isSeaMonsterDisabled());
        assertTrue(game.isSeaMonsterDisabled());
    }

    // Le vecchie coperture sono conservate nel file, ma non hanno effetto finché sono disattivate.
    @Test
    void savedDisguisesArePreservedButInactiveAfterLoading() throws IOException {
        Grid grid = new Grid();
        grid.restoreConstruction(new PowerPlant(), 5, 5);
        grid.restoreConstruction(new ConstructionCompany(), 5, 6);
        CriminalActivity shop = new CriminalActivity();
        shop.disguiseAs(ConstructionType.COMMERCIAL);
        shop.setCreationTick(31);
        grid.restoreConstruction(shop, 6, 5);
        CriminalActivity factory = new CriminalActivity();
        factory.disguiseAs(ConstructionType.INDUSTRIAL);
        grid.restoreConstruction(factory, 6, 6);
        grid.restoreConstruction(new CriminalActivity(), 6, 7);
        grid.rebuildConnectionsAfterLoad();

        Controller controller = new Controller(grid, new StandardPolicy(), 3000, 60, 0);
        String path = tempDirectory.resolve("disguises.json").toString();
        progressManager.saveGame(controller, path);
        Controller loaded = progressManager.loadGame(path);

        assertEquals(ConstructionType.CRIMINAL_ACTIVITY, loaded.getCellState(6, 5).type());
        assertEquals(ConstructionType.CRIMINAL_ACTIVITY, loaded.getCellState(6, 5).displayType());
        assertEquals(ConstructionType.CRIMINAL_ACTIVITY, loaded.getCellState(6, 6).displayType());
        assertEquals(ConstructionType.CRIMINAL_ACTIVITY, loaded.getCellState(6, 7).displayType());
        assertEquals(-900, loaded.getEconomy());

        Grid restored = loaded.createProgress().restoreGrid();
        CriminalActivity restoredShop = (CriminalActivity) restored.getCell(6, 5).getConstruction();
        assertEquals(31, restoredShop.getCreationTick());
        assertEquals(ConstructionType.COMMERCIAL, restoredShop.getDisguise());
        assertFalse(restoredShop.isDisguised());
        assertTrue(restoredShop.canBeRemovedByPolice(200));
        assertEquals(-300, restoredShop.getMoneyProduction());
        CriminalActivity restoredFactory = (CriminalActivity) restored.getCell(6, 6).getConstruction();
        assertEquals(ConstructionType.INDUSTRIAL, restoredFactory.getDisguise());
        loaded.removeConstructionByPlayer(6, 5);
        assertTrue(loaded.getCellState(6, 5).empty());
        assertThrows(IllegalStateException.class, () -> loaded.removeConstructionByPlayer(6, 6));
    }

    // Verifica che salvataggio e caricamento non causino perdite di dati.
    @Test
    void saveAndLoadPreserveProgress() throws IOException {
        Progress originalProgress = createProgress();
        Path file = tempDirectory.resolve("progress.json");

        progressManager.save(originalProgress, file.toString());

        Progress loadedProgress = progressManager.load(file.toString());

        assertTrue(Files.exists(file));
        assertEquals(20, loadedProgress.getCurrentTick());
        assertEquals(14, loadedProgress.getLastPolicyChangeTick());
        assertEquals(1800, loadedProgress.getBudget());
        assertEquals(PolicyType.ENVIRONMENTAL, loadedProgress.getPolicyType());
        assertEquals(1, loadedProgress.getConstructions().size());

        ConstructionProgress loadedConstruction = loadedProgress.getConstructions().get(0);

        assertEquals(ConstructionType.ROAD, loadedConstruction.getType());
        assertEquals(5, loadedConstruction.getRow());
        assertEquals(5, loadedConstruction.getColumn());
    }

    @Test
    void failedSerializationPreservesPreviousSave() throws IOException
    {
        Path file = tempDirectory.resolve("progress.json");
        progressManager.save(createProgress(), file.toString());
        String original = Files.readString(file);
        Progress invalid = new Progress(20, 14, 1800, PolicyType.ENVIRONMENTAL,
                List.of(new ConstructionProgress(ConstructionType.ROAD, 5, 5, 0, 0, 0, Double.NaN, 0)));
        assertThrows(IOException.class, () -> progressManager.save(invalid, file.toString()));
        assertEquals(original, Files.readString(file));
        assertEquals(20, progressManager.load(file.toString()).getCurrentTick());
        try (var files = Files.list(tempDirectory))
        {
            assertEquals(1, files.count());
        }
    }

    // Verifica che non sia possibile salvare dati nulli.
    @Test
    void saveRejectsNullProgress() {
        Path file = tempDirectory.resolve("progress.json");

        assertThrows(IllegalArgumentException.class, () -> progressManager.save(null, file.toString()));
    }

    // Un file esistente ma privo di contenuto non rappresenta un salvataggio valido.
    @Test
    void loadRejectsEmptyFile() throws IOException {
        Path file = tempDirectory.resolve("empty.json");
        Files.createFile(file);

        assertThrows(IOException.class, () -> progressManager.load(file.toString()));
    }

    // Scrive intenzionalmente un contenuto che Gson non può convertire.
    @Test
    void loadRejectsInvalidJson() throws IOException {
        Path file = tempDirectory.resolve("invalid.json");
        Files.writeString(file, "{ invalid json");

        assertThrows(IOException.class, () -> progressManager.load(file.toString()));
    }

    // Verifica che saveGame richieda al controller lo stato corrente della partita.
    @Test
    void saveGameUsesControllerProgress() throws IOException {
        Controller controller = mock(Controller.class);
        Progress progress = createProgress();
        Path file = tempDirectory.resolve("save-game.json");

        when(controller.createProgress()).thenReturn(progress);

        progressManager.saveGame(controller, file.toString());

        Progress loadedProgress = progressManager.load(file.toString());

        verify(controller).createProgress();
        assertEquals(20, loadedProgress.getCurrentTick());
        assertEquals(1800, loadedProgress.getBudget());
    }

    // Verifica che la scelta relativa alla loggia sopravviva al salvataggio e al caricamento.
    @Test
    void invitationChoiceSurvivesSaveAndLoad() throws IOException {
        Controller controller = new Controller(new Grid(), new StandardPolicy(), 2000, 500, 0);
        Path file = tempDirectory.resolve("invitation.json");

        assertTrue(controller.isFreemasonryInvitationPending());
        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.ACCEPTED));

        progressManager.saveGame(controller, file.toString());
        Controller loaded = progressManager.loadGame(file.toString());

        assertEquals(FreemasonryChoice.ACCEPTED, loaded.getFreemasonryChoice());
        assertFalse(loaded.isFreemasonryInvitationPending());
    }

    // Verifica il ripristino di un invito alla loggia ancora in attesa di risposta.
    @Test
    void pendingInvitationSurvivesSaveAndLoad() throws IOException {
        Controller controller = new Controller(new Grid(), new StandardPolicy(), 2000, 500, 0);
        Path file = tempDirectory.resolve("pending-invitation.json");

        progressManager.saveGame(controller, file.toString());
        Controller loaded = progressManager.loadGame(file.toString());

        assertEquals(FreemasonryChoice.PENDING, loaded.getFreemasonryChoice());
        assertTrue(loaded.isFreemasonryInvitationPending());
    }

    // Il salvataggio conserva un evento attivo e i tick rimanenti.
    @Test
    void saveGamePreservesActiveEvent() throws IOException
    {
        Controller controller = new Controller();
        controller.restoreEventState(new Events.EventState(EventType.ENERGY_CRISIS, 4,
                null, -1, -1, false, 0, List.of(), List.of()));
        Path file = tempDirectory.resolve("event-save.json");

        progressManager.saveGame(controller, file.toString());
        assertTrue(Files.exists(file));
        Controller restored = progressManager.loadGame(file.toString());
        assertEquals(EventType.ENERGY_CRISIS, restored.getActiveEventType());
        restored.updateOfOneTick();
        assertNull(restored.getActiveEventType());
    }

    // Verifica che il salvataggio rifiuti un controller nullo.
    @Test
    void saveGameRejectsNullController() {
        Path file = tempDirectory.resolve("save-game.json");

        assertThrows(IllegalArgumentException.class, () -> progressManager.saveGame(null, file.toString()));
    }

    // Verifica che loadGame ricostruisca un controller utilizzabile.
    @Test
    void loadGameRestoresController() throws IOException {
        Path file = tempDirectory.resolve("load-game.json");

        progressManager.save(createProgress(), file.toString());

        Controller controller = progressManager.loadGame(file.toString());

        assertEquals(1800, controller.getBudget());
        assertEquals(20, controller.getCurrentTick());
        assertEquals(6, controller.getTicksToPolicyChange());
        assertEquals("Environmental policy", controller.getCurrentPolicyName());
        assertEquals(ConstructionType.ROAD, controller.getCellState(5, 5).type());
    }

    // Crea un salvataggio valido riutilizzato dai diversi test.
    private Progress createProgress() {
        ConstructionProgress road = new ConstructionProgress(ConstructionType.ROAD, 5, 5, 0, 0, 0, 0.0, 0);

        return new Progress(20, 14, 1800, PolicyType.ENVIRONMENTAL, List.of(road));
    }
}
