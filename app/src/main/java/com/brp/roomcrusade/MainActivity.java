package com.brp.roomcrusade;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

public class MainActivity extends Activity {
    private static final int SETTINGS_REQUEST_CODE = 100;
    private GameView gameView;
    private SoundManager soundManager;
    private String playerNameFromPreset = "You";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Set window flags
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        // Initialize game view and sound manager
        gameView = new GameView(this);
        soundManager = new SoundManager(this);
        setContentView(gameView);
        
        // Apply settings from intent if available
        Intent intent = getIntent();
        if (intent != null) {
            int maxPlayers = intent.getIntExtra("maxPlayers", 10);
            int musicVolume = intent.getIntExtra("musicVolume", 100);
            int soundVolume = intent.getIntExtra("soundVolume", 100);
            boolean invincibility = intent.getBooleanExtra("invincibility", false);
            boolean invisibility = intent.getBooleanExtra("invisibility", false);
            int gameTimer = intent.getIntExtra("gameTimer", 5);
            String playerName = intent.getStringExtra("playerName");
            if (playerName != null && !playerName.isEmpty()) {
                playerNameFromPreset = playerName;
            }
            // Set max players before gameplay starts
            gameView.setMaxPlayers(maxPlayers);
            // Set debug options
            gameView.setPlayerInvincible(invincibility);
            gameView.setPlayerInvisible(invisibility);
            // Set game timer
            gameView.setGameDuration(gameTimer * 60 * 1000);
            // Set sound/music volume on the correct SoundManager
            if (gameView.getSoundManager() != null) {
                gameView.getSoundManager().setMusicVolume(musicVolume / 100f);
                gameView.getSoundManager().setSoundVolume(soundVolume / 100f);
            }
        }
    }

    private void applySettings(Intent data) {
        if (data != null) {
            // Get settings from intent
            String playerName = data.getStringExtra("playerName");
            int musicVolume = data.getIntExtra("musicVolume", 100);
            int soundVolume = data.getIntExtra("soundVolume", 100);
            int maxPlayers = data.getIntExtra("maxPlayers", 10);
            int gameTimer = data.getIntExtra("gameTimer", 5);
            boolean invincibility = data.getBooleanExtra("invincibility", false);
            boolean invisibility = data.getBooleanExtra("invisibility", false);

            // Apply settings to GameView
            if (gameView != null) {
                // Set max players (this will affect enemy count)
                gameView.setMaxPlayers(maxPlayers);
                
                // Set game timer (convert minutes to milliseconds)
                gameView.setGameDuration(gameTimer * 60 * 1000);
                
                // Set debug options
                gameView.setPlayerInvincible(invincibility);
                gameView.setPlayerInvisible(invisibility);
            }

            // Apply settings to SoundManager
            if (soundManager != null) {
                soundManager.setMusicVolume(musicVolume / 100f); // Convert to float between 0 and 1
                soundManager.setSoundVolume(soundVolume / 100f);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SETTINGS_REQUEST_CODE && resultCode == RESULT_OK) {
            applySettings(data);
        }
    }

    public void startSettingsActivity() {
        Intent settingsIntent = new Intent(this, SettingsActivity.class);
        startActivityForResult(settingsIntent, SETTINGS_REQUEST_CODE);
    }

    public String getPlayerNameFromPreset() {
        return playerNameFromPreset;
    }
}