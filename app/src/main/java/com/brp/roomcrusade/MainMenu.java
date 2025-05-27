package com.brp.roomcrusade;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;

public class MainMenu extends Activity {
    private static final String TAG = "MainMenu";
    private static final String PREFS_NAME = "RoomCrusadeSettings";
    private static final String LAST_PRESET_KEY = "LastSelectedPreset";

    private SoundManager soundManager;
    private boolean isGoingToSettings = false;
    private boolean isGoingToCredits = false;
    private boolean isGoingToTutorial = false;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Force landscape orientation
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

        // Ensure fullscreen mode
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        // Hide system UI for immersive fullscreen
        View decorView = getWindow().getDecorView();
        int uiOptions = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN;
        decorView.setSystemUiVisibility(uiOptions);

        // Set the layout
        setContentView(R.layout.activity_main_menu);

        // Initialize SoundManager and DatabaseHelper
        soundManager = new SoundManager(this);
        dbHelper = new DatabaseHelper(this);

        // Initialize buttons
        ImageButton playButton = findViewById(R.id.playButton);
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        ImageButton exitButton = findViewById(R.id.exitButton);
        ImageButton creditsButton = findViewById(R.id.creditsButton);
        ImageButton tutorialButton = findViewById(R.id.tutorialButton);

        // Set up click listeners
        playButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Play button clicked - launching MainActivity");
                try {
                    // Stop main menu theme before starting game
                    soundManager.stopMainMenuTheme();

                    // Load last used settings
                    SharedPreferences preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                    String lastPreset = preferences.getString(LAST_PRESET_KEY, "");
                    GameSettings settings = null;

                    if (!lastPreset.isEmpty()) {
                        settings = dbHelper.getPreset(lastPreset);
                    }

                    if (settings == null) {
                        settings = new GameSettings(); // Use default settings if no preset found
                    }

                    // Start game with settings
                    Intent gameIntent = new Intent(MainMenu.this, MainActivity.class);
                    gameIntent.putExtra("playerName", settings.getPlayerName());
                    gameIntent.putExtra("musicVolume", settings.getMusicVolume());
                    gameIntent.putExtra("soundVolume", settings.getSoundVolume());
                    gameIntent.putExtra("maxPlayers", settings.getMaxPlayers());
                    gameIntent.putExtra("gameTimer", settings.getGameTimer());
                    gameIntent.putExtra("invincibility", settings.isInvincibility());
                    gameIntent.putExtra("invisibility", settings.isInvisibility());
                    startActivity(gameIntent);
                    Log.d(TAG, "Game activity started successfully with settings from preset: " + lastPreset);
                } catch (Exception e) {
                    Log.e(TAG, "Error starting game activity: " + e.getMessage(), e);
                }
            }
        });

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Settings button clicked - launching Settings");
                try {
                    isGoingToSettings = true;
                    Intent settingsIntent = new Intent(MainMenu.this, SettingsActivity.class);
                    startActivity(settingsIntent);
                    Log.d(TAG, "Settings activity started successfully");
                } catch (Exception e) {
                    Log.e(TAG, "Error starting settings activity: " + e.getMessage(), e);
                }
            }
        });

        exitButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Exit button clicked - finishing activity");
                try {
                    finish();
                    Log.d(TAG, "Application finishing");
                } catch (Exception e) {
                    Log.e(TAG, "Error exiting application: " + e.getMessage(), e);
                }
            }
        });

        creditsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Credits button clicked - launching Credits");
                try {
                    isGoingToCredits = true;
                    Intent creditsIntent = new Intent(MainMenu.this, CreditsActivity.class);
                    startActivity(creditsIntent);
                    Log.d(TAG, "Credits activity started successfully");
                } catch (Exception e) {
                    Log.e(TAG, "Error starting credits activity: " + e.getMessage(), e);
                }
            }
        });

        tutorialButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Tutorial button clicked - launching Tutorial");
                try {
                    isGoingToTutorial = true;
                    Intent tutorialIntent = new Intent(MainMenu.this, TutorialActivity.class);
                    startActivity(tutorialIntent);
                    Log.d(TAG, "Tutorial activity started successfully");
                } catch (Exception e) {
                    Log.e(TAG, "Error starting tutorial activity: " + e.getMessage(), e);
                }
            }
        });

        // Start playing the main menu theme
        soundManager.playMainMenuTheme();

        Log.d(TAG, "MainMenu created and initialized");
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Only stop the music if we're not going to settings, credits, or tutorial
        if (!isGoingToSettings && !isGoingToCredits && !isGoingToTutorial && !isChangingConfigurations()) {
            soundManager.stopMainMenuTheme();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reset the navigation flags
        isGoingToSettings = false;
        isGoingToCredits = false;
        isGoingToTutorial = false;
        // Only start the music if it's not already playing
        if (soundManager != null && !soundManager.isMainMenuThemePlaying()) {
            soundManager.playMainMenuTheme();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clean up resources and ensure music is stopped
        if (soundManager != null) {
            // Make sure to stop the main menu theme before releasing
            soundManager.stopMainMenuTheme();
            soundManager.release();
            soundManager = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Only stop the music if we're not going to settings, credits, or tutorial
        if (!isGoingToSettings && !isGoingToCredits && !isGoingToTutorial && soundManager != null) {
            soundManager.stopMainMenuTheme();
        }
    }
}