package com.brp.roomcrusade;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "RoomCrusadeSettings.db";
    private static final int DATABASE_VERSION = 1;

    // Table name
    private static final String TABLE_PRESETS = "presets";

    // Column names
    private static final String COLUMN_ID = "id";
    private static final String COLUMN_PRESET_NAME = "preset_name";
    private static final String COLUMN_PLAYER_NAME = "player_name";
    private static final String COLUMN_MUSIC_VOLUME = "music_volume";
    private static final String COLUMN_SOUND_VOLUME = "sound_volume";
    private static final String COLUMN_MAX_PLAYERS = "max_players";
    private static final String COLUMN_GAME_TIMER = "game_timer";
    private static final String COLUMN_INVINCIBILITY = "invincibility";
    private static final String COLUMN_INVISIBILITY = "invisibility";

    // Create table query
    private static final String CREATE_TABLE_PRESETS = "CREATE TABLE " + TABLE_PRESETS + "("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
            + COLUMN_PRESET_NAME + " TEXT,"
            + COLUMN_PLAYER_NAME + " TEXT,"
            + COLUMN_MUSIC_VOLUME + " INTEGER,"
            + COLUMN_SOUND_VOLUME + " INTEGER,"
            + COLUMN_MAX_PLAYERS + " INTEGER,"
            + COLUMN_GAME_TIMER + " INTEGER,"
            + COLUMN_INVINCIBILITY + " INTEGER,"
            + COLUMN_INVISIBILITY + " INTEGER"
            + ")";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_PRESETS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PRESETS);
        onCreate(db);
    }

    // Save preset
    public long savePreset(GameSettings settings) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_PRESET_NAME, settings.getPresetName());
        values.put(COLUMN_PLAYER_NAME, settings.getPlayerName());
        values.put(COLUMN_MUSIC_VOLUME, settings.getMusicVolume());
        values.put(COLUMN_SOUND_VOLUME, settings.getSoundVolume());
        values.put(COLUMN_MAX_PLAYERS, settings.getMaxPlayers());
        values.put(COLUMN_GAME_TIMER, settings.getGameTimer());
        values.put(COLUMN_INVINCIBILITY, settings.isInvincibility() ? 1 : 0);
        values.put(COLUMN_INVISIBILITY, settings.isInvisibility() ? 1 : 0);

        long id = db.insert(TABLE_PRESETS, null, values);
        db.close();
        return id;
    }

    // Get all presets
    public List<GameSettings> getAllPresets() {
        List<GameSettings> presetList = new ArrayList<>();
        String selectQuery = "SELECT * FROM " + TABLE_PRESETS;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(selectQuery, null);

        if (cursor.moveToFirst()) {
            do {
                GameSettings settings = new GameSettings();
                int idIdx = cursor.getColumnIndex(COLUMN_ID);
                int presetNameIdx = cursor.getColumnIndex(COLUMN_PRESET_NAME);
                int playerNameIdx = cursor.getColumnIndex(COLUMN_PLAYER_NAME);
                int musicVolumeIdx = cursor.getColumnIndex(COLUMN_MUSIC_VOLUME);
                int soundVolumeIdx = cursor.getColumnIndex(COLUMN_SOUND_VOLUME);
                int maxPlayersIdx = cursor.getColumnIndex(COLUMN_MAX_PLAYERS);
                int gameTimerIdx = cursor.getColumnIndex(COLUMN_GAME_TIMER);
                int invincibilityIdx = cursor.getColumnIndex(COLUMN_INVINCIBILITY);
                int invisibilityIdx = cursor.getColumnIndex(COLUMN_INVISIBILITY);

                if (idIdx >= 0) settings.setId(cursor.getInt(idIdx));
                if (presetNameIdx >= 0) settings.setPresetName(cursor.getString(presetNameIdx));
                if (playerNameIdx >= 0) settings.setPlayerName(cursor.getString(playerNameIdx));
                if (musicVolumeIdx >= 0) settings.setMusicVolume(cursor.getInt(musicVolumeIdx));
                if (soundVolumeIdx >= 0) settings.setSoundVolume(cursor.getInt(soundVolumeIdx));
                if (maxPlayersIdx >= 0) settings.setMaxPlayers(cursor.getInt(maxPlayersIdx));
                if (gameTimerIdx >= 0) settings.setGameTimer(cursor.getInt(gameTimerIdx));
                if (invincibilityIdx >= 0) settings.setInvincibility(cursor.getInt(invincibilityIdx) == 1);
                if (invisibilityIdx >= 0) settings.setInvisibility(cursor.getInt(invisibilityIdx) == 1);
                
                presetList.add(settings);
            } while (cursor.moveToNext());
        }
        cursor.close();
        db.close();
        return presetList;
    }

    // Delete preset
    public void deletePreset(String presetName) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_PRESETS, COLUMN_PRESET_NAME + " = ?", new String[]{presetName});
        db.close();
    }

    // Get preset by name
    public GameSettings getPreset(String presetName) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_PRESETS, null,
                COLUMN_PRESET_NAME + " = ?", new String[]{presetName},
                null, null, null);

        GameSettings settings = null;
        if (cursor.moveToFirst()) {
            settings = new GameSettings();
            int idIdx = cursor.getColumnIndex(COLUMN_ID);
            int presetNameIdx = cursor.getColumnIndex(COLUMN_PRESET_NAME);
            int playerNameIdx = cursor.getColumnIndex(COLUMN_PLAYER_NAME);
            int musicVolumeIdx = cursor.getColumnIndex(COLUMN_MUSIC_VOLUME);
            int soundVolumeIdx = cursor.getColumnIndex(COLUMN_SOUND_VOLUME);
            int maxPlayersIdx = cursor.getColumnIndex(COLUMN_MAX_PLAYERS);
            int gameTimerIdx = cursor.getColumnIndex(COLUMN_GAME_TIMER);
            int invincibilityIdx = cursor.getColumnIndex(COLUMN_INVINCIBILITY);
            int invisibilityIdx = cursor.getColumnIndex(COLUMN_INVISIBILITY);

            if (idIdx >= 0) settings.setId(cursor.getInt(idIdx));
            if (presetNameIdx >= 0) settings.setPresetName(cursor.getString(presetNameIdx));
            if (playerNameIdx >= 0) settings.setPlayerName(cursor.getString(playerNameIdx));
            if (musicVolumeIdx >= 0) settings.setMusicVolume(cursor.getInt(musicVolumeIdx));
            if (soundVolumeIdx >= 0) settings.setSoundVolume(cursor.getInt(soundVolumeIdx));
            if (maxPlayersIdx >= 0) settings.setMaxPlayers(cursor.getInt(maxPlayersIdx));
            if (gameTimerIdx >= 0) settings.setGameTimer(cursor.getInt(gameTimerIdx));
            if (invincibilityIdx >= 0) settings.setInvincibility(cursor.getInt(invincibilityIdx) == 1);
            if (invisibilityIdx >= 0) settings.setInvisibility(cursor.getInt(invisibilityIdx) == 1);
        }
        cursor.close();
        db.close();
        return settings;
    }

    // Update preset
    public int updatePreset(GameSettings settings) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_PLAYER_NAME, settings.getPlayerName());
        values.put(COLUMN_MUSIC_VOLUME, settings.getMusicVolume());
        values.put(COLUMN_SOUND_VOLUME, settings.getSoundVolume());
        values.put(COLUMN_MAX_PLAYERS, settings.getMaxPlayers());
        values.put(COLUMN_GAME_TIMER, settings.getGameTimer());
        values.put(COLUMN_INVINCIBILITY, settings.isInvincibility() ? 1 : 0);
        values.put(COLUMN_INVISIBILITY, settings.isInvisibility() ? 1 : 0);

        int rowsAffected = db.update(TABLE_PRESETS,
                values,
                COLUMN_PRESET_NAME + " = ?",
                new String[]{settings.getPresetName()});
        db.close();
        return rowsAffected;
    }
} 