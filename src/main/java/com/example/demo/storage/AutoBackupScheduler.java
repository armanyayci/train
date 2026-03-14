package com.example.demo.storage;


import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Automatic backup scheduler that creates backups every 30 seconds
 * and cleans up auto-backup files older than 30 minutes.
 * Manual backup files are not affected by the cleanup.
 */
public class AutoBackupScheduler {
    private static final long BACKUP_INTERVAL_SECONDS = 30;
    private static final long MAX_BACKUP_AGE_MINUTES = 30;
    private static final String AUTO_BACKUP_DIR = "auto_backups";
    private static final String BACKUP_FILE_PREFIX = "auto_backup_";
    private static final String BACKUP_FILE_SUFFIX = ".db";

    private final Database database;
    private final ScheduledExecutorService scheduler;
    private volatile boolean running = false;

    /**
     * Creates a new auto backup scheduler for the given database.
     *
     * @param database the database to back up
     */
    public AutoBackupScheduler(Database database) {
        this.database = database;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "AutoBackupScheduler");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Starts the automatic backup scheduler.
     * Creates the auto backup directory if it doesn't exist.
     */
    public void start() {
        if (running) {
            return;
        }
        running = true;

        // Ensure auto backup directory exists
        File backupDir = new File(AUTO_BACKUP_DIR);
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }

        // Schedule backup task to run every 30 seconds
        scheduler.scheduleAtFixedRate(this::performBackup, 0, BACKUP_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Stops the automatic backup scheduler.
     */
    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Performs a backup and cleans up old auto-backup files.
     */
    private void performBackup() {
        try {
            // Create timestamped backup file
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            String fileName = AUTO_BACKUP_DIR + File.separator + BACKUP_FILE_PREFIX + timestamp + BACKUP_FILE_SUFFIX;

            database.backup(fileName);

            // Clean up old auto-backup files
            cleanupOldBackups();
        } catch (IOException e) {
            System.err.println("Auto backup failed: " + e.getMessage());
        }
    }

    /**
     * Deletes auto-backup files older than 30 minutes.
     * Manual backup files are not affected.
     */
    private void cleanupOldBackups() {
        File backupDir = new File(AUTO_BACKUP_DIR);
        if (!backupDir.exists() || !backupDir.isDirectory()) {
            return;
        }

        File[] backupFiles = backupDir.listFiles(new FileFilter() {
            @Override
            public boolean accept(File file) {
                return file.isFile() && file.getName().startsWith(BACKUP_FILE_PREFIX) && file.getName().endsWith(BACKUP_FILE_SUFFIX);
            }
        });

        if (backupFiles == null || backupFiles.length == 0) {
            return;
        }

        long maxAgeMillis = TimeUnit.MINUTES.toMillis(MAX_BACKUP_AGE_MINUTES);
        long currentTime = System.currentTimeMillis();

        for (File backupFile : backupFiles) {
            long fileAge = currentTime - backupFile.lastModified();
            if (fileAge > maxAgeMillis) {
                if (backupFile.delete()) {
                    System.out.println("Deleted old auto-backup: " + backupFile.getName());
                } else {
                    System.err.println("Failed to delete old auto-backup: " + backupFile.getName());
                }
            }
        }
    }

    /**
     * Checks if the scheduler is running.
     *
     * @return true if the scheduler is running
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Gets the auto backup directory path.
     *
     * @return the auto backup directory path
     */
    public static String getAutoBackupDirectory() {
        return AUTO_BACKUP_DIR;
    }
}

