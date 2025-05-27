package com.brp.roomcrusade;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {
    private static final String TAG = "SettingsActivity";
    private static final String PREFS_NAME = "RoomCrusadeSettings";
    private static final String LAST_PRESET_KEY = "LastSelectedPreset";

    private DatabaseHelper dbHelper;
    private GameSettings currentSettings;
    private SharedPreferences preferences;

    // UI Elements
    private Spinner presetSpinner;
    private EditText presetNameInput;
    private EditText playerNameInput;
    private SeekBar musicVolumeSlider;
    private SeekBar soundVolumeSlider;
    private EditText maxPlayersInput;
    private EditText gameTimerInput;
    private CheckBox invincibilityCheckbox;
    private CheckBox invisibilityCheckbox;
    private ImageButton saveSettingsButton;
    private ImageButton savePresetButton;
    private ImageButton deletePresetButton;
    private ImageButton exitButton;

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
        setContentView(R.layout.activity_settings);

        // Initialize database helper and preferences
        dbHelper = new DatabaseHelper(this);
        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // Initialize UI elements
        initializeUIElements();

        // Load presets into spinner
        loadPresets();

        // Set up listeners
        setupListeners();

        // Load last selected preset or default settings
        String lastPreset = preferences.getString(LAST_PRESET_KEY, "");
        if (!lastPreset.isEmpty()) {
            int position = ((ArrayAdapter<String>)presetSpinner.getAdapter()).getPosition(lastPreset);
            if (position >= 0) {
                presetSpinner.setSelection(position);
                loadPreset(lastPreset);
            } else {
                loadDefaultSettings();
            }
        } else {
            loadDefaultSettings();
        }

        Log.d(TAG, "Settings activity created and initialized");
    }

    private void initializeUIElements() {
        presetSpinner = findViewById(R.id.presetSpinner);
        presetNameInput = findViewById(R.id.presetNameInput);
        playerNameInput = findViewById(R.id.playerNameInput);
        musicVolumeSlider = findViewById(R.id.musicVolumeSlider);
        soundVolumeSlider = findViewById(R.id.soundVolumeSlider);
        maxPlayersInput = findViewById(R.id.maxPlayersInput);
        gameTimerInput = findViewById(R.id.gameTimerInput);
        invincibilityCheckbox = findViewById(R.id.invincibilityCheckbox);
        invisibilityCheckbox = findViewById(R.id.invisibilityCheckbox);
        saveSettingsButton = findViewById(R.id.saveSettingsButton);
        savePresetButton = findViewById(R.id.savePresetButton);
        deletePresetButton = findViewById(R.id.deletePresetButton);
        exitButton = findViewById(R.id.exitButton);
    }

    private void loadPresets() {
        List<GameSettings> presets = dbHelper.getAllPresets();
        List<String> presetNames = new ArrayList<>();
        for (GameSettings preset : presets) {
            presetNames.add(preset.getPresetName());
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, presetNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        presetSpinner.setAdapter(adapter);
    }

    private void setupListeners() {
        // Preset spinner selection listener
        presetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedPreset = parent.getItemAtPosition(position).toString();
                loadPreset(selectedPreset);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Do nothing
            }
        });

        // Save Settings button
        saveSettingsButton.setOnClickListener(v -> saveCurrentSettings());

        // Save Preset button
        savePresetButton.setOnClickListener(v -> savePreset());

        // Delete Preset button
        deletePresetButton.setOnClickListener(v -> deleteCurrentPreset());

        // Exit button
        exitButton.setOnClickListener(v -> {
            Log.d(TAG, "Exit button clicked - returning to main menu");
            finish();
        });
    }

    private void loadDefaultSettings() {
        currentSettings = new GameSettings();
        updateUIFromSettings(currentSettings);
    }

    private void loadPreset(String presetName) {
        GameSettings preset = dbHelper.getPreset(presetName);
        if (preset != null) {
            currentSettings = preset;
            updateUIFromSettings(preset);
        }
    }

    private void updateUIFromSettings(GameSettings settings) {
        presetNameInput.setText(settings.getPresetName());
        playerNameInput.setText(settings.getPlayerName());
        musicVolumeSlider.setProgress(settings.getMusicVolume());
        soundVolumeSlider.setProgress(settings.getSoundVolume());
        maxPlayersInput.setText(String.valueOf(settings.getMaxPlayers()));
        gameTimerInput.setText(String.valueOf(settings.getGameTimer()));
        invincibilityCheckbox.setChecked(settings.isInvincibility());
        invisibilityCheckbox.setChecked(settings.isInvisibility());
    }

    private void saveCurrentSettings() {
        updateSettingsFromUI();

        // Get the selected preset name from spinner if one is selected
        String selectedPreset = "";
        if (presetSpinner.getSelectedItem() != null) {
            selectedPreset = presetSpinner.getSelectedItem().toString();
        }

        // Save the selected preset name
        preferences.edit().putString(LAST_PRESET_KEY, selectedPreset).apply();

        // If a preset is selected and it matches our current preset name, load its values
        if (!selectedPreset.isEmpty() && selectedPreset.equals(currentSettings.getPresetName())) {
            GameSettings preset = dbHelper.getPreset(selectedPreset);
            if (preset != null) {
                currentSettings = preset;
            }
        }

        // Create intent to return data
        Intent resultIntent = new Intent();
        resultIntent.putExtra("playerName", currentSettings.getPlayerName());
        resultIntent.putExtra("musicVolume", currentSettings.getMusicVolume());
        resultIntent.putExtra("soundVolume", currentSettings.getSoundVolume());
        resultIntent.putExtra("maxPlayers", currentSettings.getMaxPlayers());
        resultIntent.putExtra("gameTimer", currentSettings.getGameTimer());
        resultIntent.putExtra("invincibility", currentSettings.isInvincibility());
        resultIntent.putExtra("invisibility", currentSettings.isInvisibility());

        setResult(RESULT_OK, resultIntent);
        Toast.makeText(this, "Settings saved!", Toast.LENGTH_SHORT).show();
    }

    private void savePreset() {
        updateSettingsFromUI();

        if (presetNameInput.getText().toString().isEmpty()) {
            Toast.makeText(this, "Please enter a preset name", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if preset already exists
        GameSettings existingPreset = dbHelper.getPreset(currentSettings.getPresetName());
        if (existingPreset != null) {
            // Update existing preset
            dbHelper.updatePreset(currentSettings);
        } else {
            // Create new preset
            dbHelper.savePreset(currentSettings);
        }

        // Save the current preset name
        preferences.edit().putString(LAST_PRESET_KEY, currentSettings.getPresetName()).apply();

        loadPresets(); // Refresh the spinner

        // Select the saved preset in the spinner
        int position = ((ArrayAdapter<String>)presetSpinner.getAdapter()).getPosition(currentSettings.getPresetName());
        if (position >= 0) {
            presetSpinner.setSelection(position);
        }

        Toast.makeText(this, "Preset saved!", Toast.LENGTH_SHORT).show();
    }

    private void deleteCurrentPreset() {
        String presetName = presetNameInput.getText().toString();
        if (!presetName.isEmpty()) {
            dbHelper.deletePreset(presetName);

            // Clear the last selected preset if it was the one we just deleted
            String lastPreset = preferences.getString(LAST_PRESET_KEY, "");
            if (lastPreset.equals(presetName)) {
                preferences.edit().remove(LAST_PRESET_KEY).apply();
            }

            loadPresets(); // Refresh the spinner
            loadDefaultSettings(); // Reset to default settings
            Toast.makeText(this, "Preset deleted!", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSettingsFromUI() {
        currentSettings.setPresetName(presetNameInput.getText().toString());
        currentSettings.setPlayerName(playerNameInput.getText().toString());
        currentSettings.setMusicVolume(musicVolumeSlider.getProgress());
        currentSettings.setSoundVolume(soundVolumeSlider.getProgress());

        try {
            int maxPlayers = Integer.parseInt(maxPlayersInput.getText().toString());
            currentSettings.setMaxPlayers(maxPlayers);
        } catch (NumberFormatException e) {
            currentSettings.setMaxPlayers(1); // Default to 1 if invalid input
        }

        try {
            int gameTimer = Integer.parseInt(gameTimerInput.getText().toString());
            currentSettings.setGameTimer(gameTimer);
        } catch (NumberFormatException e) {
            currentSettings.setGameTimer(5); // Default to 5 minutes if invalid input
        }

        currentSettings.setInvincibility(invincibilityCheckbox.isChecked());
        currentSettings.setInvisibility(invisibilityCheckbox.isChecked());
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Don't stop the music when pausing the settings activity
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Don't restart the music when resuming the settings activity
        // The music should continue playing from the MainMenu activity
    }
}