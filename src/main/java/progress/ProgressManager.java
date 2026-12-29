package progress;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.channels.FileChannel;
import com.google.gson.JsonParseException;
import controller.Controller;
import model.AchievementManager;

import java.io.Reader;
/* Gestisce il salvataggio e il caricamento della partita
   mediante la conversione degli oggetti in formato JSON. */
public class ProgressManager
{
    private final Gson gson;

    // Configura Gson affinché produca un file JSON leggibile e indentato.

    public ProgressManager()
    {
        gson = new GsonBuilder().setPrettyPrinting().create();
    }

    /* Converte lo stato della partita in JSON
   e lo scrive nel percorso specificato. */

    public void save(Progress progress, String filePath)
            throws IOException
    {
        if (progress == null)
        {
            throw new IllegalArgumentException("progress.Progress cannot be null");
        }

        Path path = Path.of(filePath).toAbsolutePath();
        // Scrive nella stessa cartella: il file precedente rimane intatto fino alla sostituzione.
        Path temporary = Files.createTempFile(path.getParent(), "simcity-", ".tmp");
        try
        {
            try (Writer writer = Files.newBufferedWriter(temporary))
            {
                gson.toJson(progress, writer);
            }
            catch (RuntimeException error)
            {
                throw new IOException("Unable to serialize the game", error);
            }
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE))
            {
                channel.force(true);
            }
            // Se il filesystem non supporta la sostituzione atomica, il salvataggio fallisce
            // senza rischiare di sovrascrivere quello precedente.
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    // Legge un file JSON e ricostruisce l'oggetto contenente lo stato salvato della partita.

    public Progress load(String filePath) throws IOException
    {
        Path path = Path.of(filePath);

        try (Reader reader = Files.newBufferedReader(path))
        {
            Progress progress = gson.fromJson(reader, Progress.class);

            if (progress == null)
            {
                throw new IOException("The save file is empty");
            }

            return progress;
        }
        catch (JsonParseException exception)
        {
            throw new IOException("The save file contains invalid JSON", exception);
        }
    }
    /* Ottiene lo stato corrente dal controller
       e lo salva nel file specificato. */

    public void saveGame(Controller controller, String filePath)
            throws IOException
    {
        if (controller == null)
        {
            throw new IllegalArgumentException("controller.Controller cannot be null");
        }

        // Anche gli eventi attivi sono ora inclusi nello stato persistente.
        Progress progress = controller.createProgress();

        save(progress, filePath);
    }

    /* Carica lo stato dal file e ricostruisce
   il controller completo della partita. */

    public Controller loadGame(String filePath)
            throws IOException
    {
        Progress progress = load(filePath);

        return progress.restoreController();
    }

    public Controller loadGame(String filePath, AchievementManager achievementManager)
            throws IOException
    {
        if (achievementManager == null)
        {
            throw new IllegalArgumentException("Achievement manager cannot be null");
        }

        Progress progress = load(filePath);

        return progress.restoreController(achievementManager);
    }
}