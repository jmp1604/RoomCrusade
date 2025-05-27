package com.brp.roomcrusade;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.media.MediaPlayer;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class SoundManager {
    private final Context context;
    private SoundPool soundPool;
    private MediaPlayer musicPlayer;
    private float soundVolume = 1.0f;
    private float musicVolume = 1.0f;
    private final Random random;
    private final List<Integer> musicPlaylist;
    private int currentMusicIndex = -1;
    private long lastPlayerHurtTime = 0;
    private static final long PLAYER_HURT_COOLDOWN = 2000; // 2 seconds cooldown for hurt sound
    private boolean isPlayerInDeathState = false; // Flag to prevent overlapping player sounds
    private boolean isPlayerInPainState = false; // Flag to prevent overlapping pain state sound
    private boolean isMainMenuThemePlaying = false;

    // Sound effect IDs (now public for access in GameView)
    public int aiPlayerDeathSoundId;
    public int aiPlayerPainSoundId;
    public int aiEnemyFireSoundId;
    public int dbShotgunSoundId;
    public int machinegunSoundId;
    public int smgSoundId;
    public int pistolSoundId;
    public int itemUpSoundId;
    public int gunPickupSoundId;
    public int largeItemSoundId;
    public int playerDeathSoundId;
    public int playerHurtSoundId;
    public int playerPainSoundId;

    // Tyrant sound effect IDs
    public int tyrantAttackSoundId;
    public int tyrantContactSoundId;
    public int tyrantCallSoundId;
    public int tyrantDeathSoundId;
    public int tyrantPainSoundId;
    public int tyrantSpecialSoundId;
    public int tyrantWalkSoundId;

    // --- Endgame music playlist fields ---
    private boolean endgamePlaylistActive = false;
    private boolean finalThemePlayed = false;
    private final List<Integer> endgamePlaylist = new ArrayList<>();
    private int lastMidThemeIndex = -1;

    public SoundManager(Context context) {
        this.context = context;
        this.random = new Random();
        this.musicPlaylist = new ArrayList<>();

        // Initialize SoundPool for sound effects
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(audioAttributes)
                .build();

        // Load sound effects from raw
        loadSoundEffects();

        // Initialize music playlist (theme1.ogg to theme5.ogg)
        musicPlaylist.add(R.raw.theme1);
        musicPlaylist.add(R.raw.theme2);
        musicPlaylist.add(R.raw.theme3);
        musicPlaylist.add(R.raw.theme4);
        musicPlaylist.add(R.raw.theme5);
    }

    private void loadSoundEffects() {
        aiPlayerDeathSoundId = soundPool.load(context, R.raw.ai_player_death, 1);
        aiPlayerPainSoundId = soundPool.load(context, R.raw.ai_player_painstate, 1);
        aiEnemyFireSoundId = soundPool.load(context, R.raw.ai_enemy_fire, 1);
        dbShotgunSoundId = soundPool.load(context, R.raw.dbshotgun, 1);
        machinegunSoundId = soundPool.load(context, R.raw.machinegun, 1);
        smgSoundId = soundPool.load(context, R.raw.smg, 1);
        pistolSoundId = soundPool.load(context, R.raw.pistol, 1);
        itemUpSoundId = soundPool.load(context, R.raw.item_up, 1);
        gunPickupSoundId = soundPool.load(context, R.raw.gun_pickup, 1);
        largeItemSoundId = soundPool.load(context, R.raw.large_item, 1);
        playerDeathSoundId = soundPool.load(context, R.raw.player_death, 1);
        playerHurtSoundId = soundPool.load(context, R.raw.player_hurt, 1);
        playerPainSoundId = soundPool.load(context, R.raw.player_painstate, 1);

        // Load Tyrant sound effects
        try {
            tyrantAttackSoundId = soundPool.load(context, R.raw.tyrantattack, 1);
            tyrantContactSoundId = soundPool.load(context, R.raw.tyrantcontact, 1);
            tyrantCallSoundId = soundPool.load(context, R.raw.tyrantcall, 1);
            tyrantDeathSoundId = soundPool.load(context, R.raw.tyrantdeath, 1);
            tyrantPainSoundId = soundPool.load(context, R.raw.tyrantpain, 1);
            tyrantSpecialSoundId = soundPool.load(context, R.raw.tyrantspecial, 1);
            tyrantWalkSoundId = soundPool.load(context, R.raw.tyrantwalk, 1);
        } catch (Exception e) {
            Log.e("SoundManager", "Error loading Tyrant sounds: " + e.getMessage());
            // Fallback to regular sounds if Tyrant sounds are missing
            tyrantAttackSoundId = aiEnemyFireSoundId;
            tyrantContactSoundId = largeItemSoundId;
            tyrantCallSoundId = largeItemSoundId;
            tyrantDeathSoundId = aiPlayerDeathSoundId;
            tyrantPainSoundId = aiPlayerPainSoundId;
            tyrantSpecialSoundId = dbShotgunSoundId;
            tyrantWalkSoundId = pistolSoundId;
        }
    }

    public void setSoundVolume(float volume) {
        this.soundVolume = Math.max(0.0f, Math.min(1.0f, volume));
    }

    public void setMusicVolume(float volume) {
        this.musicVolume = Math.max(0.0f, Math.min(1.0f, volume));
        if (musicPlayer != null) {
            musicPlayer.setVolume(musicVolume, musicVolume);
        }
    }

    // Play sound with dynamic volume based on distance
    public void playSoundWithDistance(int soundId, double playerX, double playerZ, double eventX, double eventZ) {
        double distance = Math.sqrt((playerX - eventX) * (playerX - eventX) + (playerZ - eventZ) * (playerZ - eventZ));
        double maxDistance = 20.0;
        double volumeFactor = 1.0 - (distance / maxDistance);
        volumeFactor = volumeFactor * volumeFactor;
        float volume = (float) Math.max(0.2, Math.min(1.0, volumeFactor)) * soundVolume;
        soundPool.play(soundId, volume, volume, 1, 0, 1.0f);
    }

    // Play sound without distance adjustment
    public void playSound(int soundId) {
        soundPool.play(soundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    // Player-specific sound methods with overlap prevention
    public void playPlayerDeathSound() {
        if (!isPlayerInDeathState) {
            isPlayerInDeathState = true;
            soundPool.play(playerDeathSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
        }
    }

    public void playPlayerHurtSound() {
        long currentTime = System.currentTimeMillis();
        if (!isPlayerInDeathState && !isPlayerInPainState &&
                (currentTime - lastPlayerHurtTime >= PLAYER_HURT_COOLDOWN)) {
            lastPlayerHurtTime = currentTime;
            soundPool.play(playerHurtSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
        }
    }

    public void playPlayerPainSound() {
        if (!isPlayerInDeathState && !isPlayerInPainState) {
            isPlayerInPainState = true;
            soundPool.play(playerPainSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
        }
    }

    // Reset player sound states after death or pain state ends
    public void resetPlayerSoundStates(boolean isDeath) {
        if (isDeath) {
            isPlayerInDeathState = false;
        }
        isPlayerInPainState = false;
    }

    // Specific sound methods
    public void playAiPlayerDeathSound(double playerX, double playerZ, double aiX, double aiZ) {
        playSoundWithDistance(aiPlayerDeathSoundId, playerX, playerZ, aiX, aiZ);
    }

    public void playAiPlayerPainSound(double playerX, double playerZ, double aiX, double aiZ) {
        playSoundWithDistance(aiPlayerPainSoundId, playerX, playerZ, aiX, aiZ);
    }

    public void playAiEnemyFireSound(double playerX, double playerZ, double aiX, double aiZ) {
        playSoundWithDistance(aiEnemyFireSoundId, playerX, playerZ, aiX, aiZ);
    }

    public void playDbShotgunSound() {
        soundPool.play(dbShotgunSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playMachinegunSound() {
        soundPool.play(machinegunSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playSmgSound() {
        soundPool.play(smgSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playPistolSound() {
        soundPool.play(pistolSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playItemUpSound() {
        soundPool.play(itemUpSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playGunPickupSound() {
        soundPool.play(gunPickupSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    public void playLargeItemSound() {
        soundPool.play(largeItemSoundId, soundVolume, soundVolume, 1, 0, 1.0f);
    }

    // Tyrant sound methods
    public void playTyrantAttackSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantAttackSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    public void playTyrantContactSound(double playerX, double playerZ, double contactX, double contactZ) {
        playSoundWithDistance(tyrantContactSoundId, playerX, playerZ, contactX, contactZ);
    }

    public void playTyrantCallSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantCallSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    public void playTyrantDeathSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantDeathSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    public void playTyrantPainSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantPainSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    public void playTyrantSpecialSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantSpecialSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    public void playTyrantWalkSound(double playerX, double playerZ, double tyrantX, double tyrantZ) {
        playSoundWithDistance(tyrantWalkSoundId, playerX, playerZ, tyrantX, tyrantZ);
    }

    // Music management
    public void startMusic() {
        if (!isMainMenuThemePlaying) {
        playNextMusic();
        }
    }

    private void playNextMusic() {
        if (musicPlayer != null) {
            musicPlayer.stop();
            musicPlayer.release();
        }

        // Randomly select the next track, ensuring it's different from the current one
        int nextIndex;
        do {
            nextIndex = random.nextInt(musicPlaylist.size());
        } while (nextIndex == currentMusicIndex && musicPlaylist.size() > 1);
        currentMusicIndex = nextIndex;

        musicPlayer = MediaPlayer.create(context, musicPlaylist.get(currentMusicIndex));
        if (musicPlayer != null) {
            musicPlayer.setVolume(musicVolume, musicVolume);
            musicPlayer.setLooping(false);
            musicPlayer.setOnCompletionListener(mp -> playNextMusic());
            musicPlayer.start();
        } else {
            Log.e("SoundManager", "Failed to create MediaPlayer for music track: " + currentMusicIndex);
        }
    }

    public void stopMusic() {
        if (musicPlayer != null) {
            musicPlayer.stop();
            musicPlayer.release();
            musicPlayer = null;
            isMainMenuThemePlaying = false;
        }
    }

    public void release() {
        stopMusic();
        soundPool.release();
    }

    public void playMainMenuTheme() {
        stopMusic(); // Stop any currently playing music

        try {
            musicPlayer = MediaPlayer.create(context, R.raw.main_theme);
            if (musicPlayer != null) {
                musicPlayer.setVolume(musicVolume, musicVolume);
                musicPlayer.setLooping(true); // Enable immediate looping
                musicPlayer.start();
                isMainMenuThemePlaying = true;
                Log.d("SoundManager", "Main menu theme started with looping enabled");
            } else {
                Log.e("SoundManager", "Failed to create MediaPlayer for main menu theme");
            }
        } catch (Exception e) {
            Log.e("SoundManager", "Error playing main menu theme: " + e.getMessage(), e);
        }
    }

    public void stopMainMenuTheme() {
        if (isMainMenuThemePlaying && musicPlayer != null) {
            musicPlayer.stop();
            musicPlayer.release();
            musicPlayer = null;
            isMainMenuThemePlaying = false;
            Log.d("SoundManager", "Main menu theme stopped");
        }
    }

    public boolean isMainMenuThemePlaying() {
        return isMainMenuThemePlaying && musicPlayer != null && musicPlayer.isPlaying();
    }

    public void playMainTheme() {
        try {
            // Stop any currently playing music
            if (musicPlayer != null) {
                musicPlayer.stop();
                musicPlayer.release();
                musicPlayer = null;
            }
            // Start main_theme.ogg from res/raw
            musicPlayer = MediaPlayer.create(context, R.raw.main_theme);
            musicPlayer.setLooping(true);
            musicPlayer.setVolume(musicVolume, musicVolume);
            musicPlayer.start();
        } catch (Exception e) {
            Log.e("SoundManager", "Failed to play main_theme", e);
        }
    }

    public void startEndgamePlaylist() {
        endgamePlaylistActive = true;
        finalThemePlayed = false;
        lastMidThemeIndex = -1;
        if (musicPlayer != null) {
            musicPlayer.stop();
            musicPlayer.release();
        }
        playNextEndgameTrack();
    }

    private void playNextEndgameTrack() {
        if (!finalThemePlayed) {
            // Play finaltheme1.ogg first
            finalThemePlayed = true;
            musicPlayer = MediaPlayer.create(context, R.raw.finaltheme1);
            if (musicPlayer != null) {
                musicPlayer.setVolume(musicVolume, musicVolume);
                musicPlayer.setLooping(false);
                musicPlayer.setOnCompletionListener(mp -> playNextEndgameTrack());
                musicPlayer.start();
            }
        } else {
            // Play a random midtheme1-6, never repeat the same track twice in a row
            if (endgamePlaylist.isEmpty()) {
                endgamePlaylist.add(R.raw.midtheme1);
                endgamePlaylist.add(R.raw.midtheme2);
                endgamePlaylist.add(R.raw.midtheme3);
                endgamePlaylist.add(R.raw.midtheme4);
                endgamePlaylist.add(R.raw.midtheme5);
                endgamePlaylist.add(R.raw.midtheme6);
            }
            int nextIndex;
            do {
                nextIndex = random.nextInt(endgamePlaylist.size());
            } while (nextIndex == lastMidThemeIndex && endgamePlaylist.size() > 1);
            lastMidThemeIndex = nextIndex;
            int resId = endgamePlaylist.get(nextIndex);
            if (musicPlayer != null) {
                musicPlayer.stop();
                musicPlayer.release();
            }
            musicPlayer = MediaPlayer.create(context, resId);
            if (musicPlayer != null) {
                musicPlayer.setVolume(musicVolume, musicVolume);
                musicPlayer.setLooping(false);
                musicPlayer.setOnCompletionListener(mp -> playNextEndgameTrack());
                musicPlayer.start();
            }
        }
    }

    public boolean isEndgamePlaylistActive() {
        return endgamePlaylistActive;
    }

    public void stopEndgamePlaylist() {
        endgamePlaylistActive = false;
        finalThemePlayed = false;
        lastMidThemeIndex = -1;
        if (musicPlayer != null) {
            musicPlayer.stop();
            musicPlayer.release();
            musicPlayer = null;
        }
    }
}