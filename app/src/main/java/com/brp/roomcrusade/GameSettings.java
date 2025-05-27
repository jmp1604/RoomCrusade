package com.brp.roomcrusade;

public class GameSettings {
    private int id;
    private String presetName;
    private String playerName;
    private int musicVolume;
    private int soundVolume;
    private int maxPlayers;
    private int gameTimer;
    private boolean invincibility;
    private boolean invisibility;

    // Default constructor
    public GameSettings() {
        // Set default values
        this.musicVolume = 100;
        this.soundVolume = 100;
        this.maxPlayers = 10; // Default max players
        this.gameTimer = 5; // Default 5 minutes
        this.invincibility = false;
        this.invisibility = false;
    }

    // Getters and Setters
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getPresetName() {
        return presetName;
    }

    public void setPresetName(String presetName) {
        this.presetName = presetName;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public int getMusicVolume() {
        return musicVolume;
    }

    public void setMusicVolume(int musicVolume) {
        this.musicVolume = Math.max(0, Math.min(100, musicVolume));
    }

    public int getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(int soundVolume) {
        this.soundVolume = Math.max(0, Math.min(100, soundVolume));
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = Math.max(1, maxPlayers); // Minimum 1 player
    }

    public int getGameTimer() {
        return gameTimer;
    }

    public void setGameTimer(int gameTimer) {
        this.gameTimer = Math.max(5, gameTimer); // Minimum 5 minutes
    }

    public boolean isInvincibility() {
        return invincibility;
    }

    public void setInvincibility(boolean invincibility) {
        this.invincibility = invincibility;
    }

    public boolean isInvisibility() {
        return invisibility;
    }

    public void setInvisibility(boolean invisibility) {
        this.invisibility = invisibility;
    }
} 