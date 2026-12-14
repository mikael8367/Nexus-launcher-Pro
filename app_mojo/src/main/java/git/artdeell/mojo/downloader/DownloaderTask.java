package git.artdeell.mojo.downloader;

import android.util.Log;

import java.io.IOException;
import java.io.InterruptedIOException;

public abstract class DownloaderTask implements Runnable {
    protected final TaskMetadata mMetadata;
    protected final Downloader mDownloader;

    protected DownloaderTask(TaskMetadata mMetadata, Downloader mHostDownloader) {
        this.mMetadata = mMetadata;
        this.mDownloader = mHostDownloader;
    }

    @Override
    public final void run() {
        try {
            performTask();
        } catch (InterruptedIOException e) {
            // Interrupção real (shutdown) é silenciosa; timeout de socket é falha de rede.
            if (!Thread.currentThread().isInterrupted()) {
                mDownloader.taskException(e);
            }
        } catch (IOException e) {
            mDownloader.taskException(e);
        } catch (Throwable t) {
            // Nunca deixar uma exceção inesperada travar o contador de downloads.
            mDownloader.fatalTaskException(t);
            Log.e("DownloaderTask", "Fatal error during download task", t);
        }
    }

    protected abstract void performTask() throws IOException;
}
