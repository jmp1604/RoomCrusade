package com.brp.roomcrusade;

import androidx.annotation.NonNull;
import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Stack;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    private static final int MAP_WIDTH = 50;
    private static final int MAP_HEIGHT = 50;
    private static final double FOV = 60.0;
    private static final double MAX_RENDER_DISTANCE = 40.0;
    private static final double PLAYER_SPEED = 0.15;
    private static final double PLAYER_ROTATION = 5.0;
    private static final double PISTOL_COOLDOWN = 0.5;
    private static final double PAIN_DURATION = 0.6;
    private static final double MIN_ENGAGE_DISTANCE = 5.0;
    private static final double AI_SPEED_FACTOR = 0.8;
    private static final double MIN_SCALING_DISTANCE = 0.5;
    private static final double STUCK_THRESHOLD = 0.01;
    private static final int WEAPON_PISTOL = 0;
    private static final int WEAPON_SMG = 1;
    private static final int WEAPON_SHOTGUN = 2;
    private static final int WEAPON_MACHINEGUN = 3;
    private static final long MINUTE_IN_MS = 60 * 1000; // One minute in milliseconds
    private static final long MIN_GAME_DURATION_MS = 5 * MINUTE_IN_MS; // Minimum 5 minutes
    private long gameDurationMs = MIN_GAME_DURATION_MS; // Current game duration, can be changed
    private boolean isFiring = false;

    private static final double DAMAGE_FLASH_DURATION = 0.2;
    private static final double DEATH_FADE_DURATION = 5.0;

    // Boss phase flag
    private boolean isBossPhaseActive = false;
    private boolean bossPhaseInitialized = false;

    // Game end flags
    private boolean isGameOver = false;
    private Player gameWinner = null;
    private String winReason = "";

    // Tyrant boss constants
    private static final int TYRANT_HEALTH = 3000; // Modified from 2000 to 3000
    private static final int TYRANT_ARMOR = 1200; // Modified from 2000 to 1000
    private static final double TYRANT_DAMAGE_REDUCTION = 0.70; // Increased from 0.60 to 0.70
    private static final double TYRANT_PAIN_TOLERANCE = 0.80;
    private static final int TYRANT_DAMAGE = 80; // Nerfed from 120 to 80
    private static final double TYRANT_PROJECTILE_SPEED = PLAYER_SPEED * 0.90; // Increased back to 0.90 from 0.70
    private static final double TYRANT_SPECIAL_CHARGE_TIME = 1.0;
    private static final double TYRANT_SPECIAL_MIN_COOLDOWN = 18.0; // 18 seconds minimum cooldown (reduced from 20)
    private static final double TYRANT_SPECIAL_MAX_COOLDOWN = 35.0; // 35 seconds maximum cooldown (reduced from 40)

    // Visual effect variables
    private double damageFlashTimer = 0;
    private double stunFlashTimer = 0;
    private double deathFadeTimer = 0;
    private Paint flashPaint;

    // Blood particle system for Tyrant
    private List<BloodParticle> bloodParticles = new ArrayList<>();

    private final SurfaceHolder holder;
    private Thread gameThread;
    private boolean running;
    private final int screenWidth;
    private final int screenHeight;
    private final float density;
    private int[][] grid;
    private List<Player> players = new ArrayList<>();
    private Player humanPlayer;
    private Bitmap[] pistolSprites;
    private Bitmap[][] enemySprites;
    private Bitmap[] deathSprites;
    private RaycastColumn[] raycastData;
    private final Paint spritePaint;
    private final Paint ceilingPaint;
    private final Paint floorPaint;
    private final Paint wallPaint;
    private Joystick movementJoystick;
    private Joystick lookJoystick;
    private RectF shootButton;
    private final Random random;
    private boolean touchedShootButton = false;
    private List<Pickup> pickups = new ArrayList<>();
    private List<int[]> pickupQueue = new ArrayList<>();
    private Bitmap[] smgSprites;
    private Bitmap[] shotgunSprites;
    private Bitmap[] machinegunSprites;
    private RectF switchButton;
    private boolean isPlayerInvincible = false;
    private boolean isPlayerInvisible = false;

    // Tyrant boss
    private Tyrant tyrant;
    private boolean tyrantSpawned = false;
    private Bitmap[][] tyrantSprites;
    private Bitmap[] tyrantDeathSprites;
    private Paint projectilePaint;

    // Tyrant sound IDs
    private int tyrantAttackSoundId;
    private int tyrantContactSoundId;
    private int tyrantCallSoundId;
    private int tyrantDeathSoundId;
    private int tyrantPainSoundId;
    private int tyrantSpecialSoundId;
    private int tyrantWalkSoundId;

    private SoundManager soundManager;

    // Minimap variables
    private static final boolean ENABLE_MINIMAP = true;
    private static final float MINIMAP_SIZE_FACTOR = 0.15f;
    private Paint minimapPaint;
    private Paint playerDotPaint;
    private Paint aiDotPaint;

    // Game timer variables
    private long gameStartTime;
    private long timeRemainingMs;
    private Paint timerPaint;
    private final Map<Player, Integer> playerKills = new HashMap<>();
    private final Map<Player, Integer> playerDeaths = new HashMap<>();

    private int desiredMaxPlayers = 10; // Default, can be set by setMaxPlayers

    // Pause menu overlay state
    private boolean showPauseMenu = false;
    private RectF timerBounds; // For clickable timer
    private RectF exitButtonBounds;
    private RectF returnButtonBounds;
    private Bitmap exitButtonBitmap;
    private RectF pauseButtonBounds;
    private Bitmap pauseButtonBitmap;

    // Add fields for leaderboard scrolling
    private float leaderboardScrollOffset = 0;
    private float leaderboardMaxScroll = 0;
    private float leaderboardLastTouchY = -1;

    // --- Add fields at the top of GameView ---
    private Bitmap skyboxBitmap;
    private boolean mainThemeStarted = false;

    // Add this near other constants at the top of the file
    private static final double PLAYER_AGGRESSION_MULTIPLIER = 0.5;

    static class Player {
        double x, y, z, yaw, dx, dz;
        int health, armor;
        double damageReduction;
        String state;
        double stateTimer;
        double cooldown;
        boolean isAI;
        double targetX, targetZ;
        double animationTimer;
        double prevX, prevZ;
        boolean isStuck;
        int weaponType;
        int smgMachinegunAmmo;
        int shotgunAmmo;
        String name;
        double despawnTimer; // Timer for despawning dead AI players during boss phase

        Player(double x, double z, boolean isAI) {
            this.x = x;
            this.y = 0.5;
            this.z = z;
            this.yaw = 0;
            this.health = 100;
            this.armor = 25;
            this.damageReduction = 0.0;
            this.state = "idle";
            this.stateTimer = 0;
            this.cooldown = 0;
            this.isAI = isAI;
            this.targetX = x;
            this.targetZ = z;
            this.animationTimer = 0;
            this.prevX = x;
            this.prevZ = z;
            this.isStuck = false;
            this.weaponType = WEAPON_PISTOL;
            this.smgMachinegunAmmo = 0;
            this.shotgunAmmo = 0;
            this.name = isAI ? "AI" : "Player";
            this.despawnTimer = 0;
        }

        int getWeaponType() {
            return weaponType;
        }

        void setWeaponType(int type) {
            this.weaponType = type;
        }

        Bitmap getCurrentWeaponFrame(Bitmap[] pistolSprites, Bitmap[] smgSprites, Bitmap[] shotgunSprites, Bitmap[] machinegunSprites) {
            Bitmap[] currentSprites;
            int frameCount;
            switch (weaponType) {
                case GameView.WEAPON_SMG:
                    currentSprites = smgSprites;
                    frameCount = 4;
                    break;
                case GameView.WEAPON_SHOTGUN:
                    currentSprites = shotgunSprites;
                    frameCount = 9;
                    break;
                case GameView.WEAPON_MACHINEGUN:
                    currentSprites = machinegunSprites;
                    frameCount = 5;
                    break;
                default:
                    currentSprites = pistolSprites;
                    frameCount = 5;
                    break;
            }

            if (state.equals("firing")) {
                if (weaponType == GameView.WEAPON_PISTOL) {
                    int frame = 1; // Start with the first firing frame
                    if (stateTimer <= PISTOL_COOLDOWN / 2) frame = 2; // Move to second firing frame halfway
                    if (stateTimer <= 0) {
                        state = "cooldown";
                        stateTimer = PISTOL_COOLDOWN;
                    }
                    return currentSprites[frame];
                } else if (weaponType == GameView.WEAPON_SHOTGUN) {
                    double firingDuration = 0.4;
                    int frame = 1 + (int) ((1 - stateTimer / firingDuration) * 3) % 3;
                    if (stateTimer <= 0) {
                        state = "cooldown";
                        stateTimer = 0.4;
                    }
                    return currentSprites[frame];
                } else if (weaponType == GameView.WEAPON_MACHINEGUN) {
                    int frame = 1 + (int) (stateTimer / 0.033) % 3;
                    if (stateTimer <= 0) {
                        state = "cooldown";
                        stateTimer = 0.1;
                    }
                    return currentSprites[frame];
                } else {
                    int frame = 1 + (int) (stateTimer / 0.25) % 2;
                    if (stateTimer <= 0) {
                        state = "cooldown";
                        stateTimer = 0.5;
                    }
                    return currentSprites[frame];
                }
            } else if (state.equals("cooldown")) {
                if (weaponType == GameView.WEAPON_PISTOL) {
                    int frame = 3; // Start with the first cooldown frame
                    if (stateTimer <= PISTOL_COOLDOWN / 2) frame = 4; // Move to second cooldown frame halfway
                    if (stateTimer <= 0) state = "idle";
                    return currentSprites[frame];
                } else if (weaponType == GameView.WEAPON_SHOTGUN) {
                    double cooldownDuration = 0.4;
                    int frame = 4 + (int) ((1 - stateTimer / cooldownDuration) * 5) % 5;
                    if (stateTimer <= 0) state = "idle";
                    return currentSprites[frame];
                } else if (weaponType == GameView.WEAPON_MACHINEGUN) {
                    if (stateTimer <= 0) state = "idle";
                    return currentSprites[4];
                } else {
                    if (stateTimer <= 0) state = "idle";
                    return currentSprites[3];
                }
            }
            return currentSprites[0];
        }

        String getAmmo() {
            switch (weaponType) {
                case WEAPON_SMG:
                case WEAPON_MACHINEGUN:
                    return smgMachinegunAmmo + "/200";
                case WEAPON_SHOTGUN:
                    return shotgunAmmo + "/80";
                default:
                    return "∞";
            }
        }
    }


    static class RaycastColumn {
        double distance;
        int drawStart, drawEnd;
        double wallX;
        int side;

        RaycastColumn(double distance, int drawStart, int drawEnd, double wallX, int side) {
            this.distance = distance;
            this.drawStart = drawStart;
            this.drawEnd = drawEnd;
            this.wallX = wallX;
            this.side = side;
        }
    }

    static class Joystick {
        float centerX, centerY, radius, dx, dz;
        int pointerId = -1;

        Joystick(float centerX, float centerY, float radius) {
            this.centerX = centerX;
            this.centerY = centerY;
            this.radius = radius;
        }

        boolean isTouched(float x, float y) {
            float dist = (float) Math.sqrt((x - centerX) * (x - centerX) + (y - centerY) * (y - centerY));
            return dist <= radius;
        }

        void update(float x, float y) {
            float vecX = x - centerX;
            float vecY = y - centerY;
            float mag = (float) Math.sqrt(vecX * vecX + vecY * vecY);
            if (mag > radius) {
                vecX = vecX * radius / mag;
                vecY = vecY * radius / mag;
            }
            dx = vecX / radius;
            dz = -vecY / radius;
            Log.d("Joystick", "Updated: dx=" + dx + ", dz=" + dz);
        }

        void reset() {
            dx = dz = 0;
        }
    }

    static class BloodParticle {
        double x, y, z;
        double dx, dy, dz;
        double life;
        double maxLife;
        int size;

        BloodParticle(double x, double y, double z, double dx, double dy, double dz, double life, int size) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.life = life;
            this.maxLife = life;
            this.size = size;
        }

        void update() {
            // Update position
            x += dx * 0.016; // Assuming 60 FPS
            y += dy * 0.016;
            z += dz * 0.016;

            // Apply gravity to Y
            dy -= 9.8 * 0.016; // Gravity

            // Apply air resistance
            dx *= 0.98;
            dz *= 0.98;

            // Decrease life
            life -= 0.016;
        }

        boolean isAlive() {
            return life > 0;
        }

        int getAlpha() {
            return (int) (255 * (life / maxLife));
        }
    }

    static class Pickup {
        double x, z;
        String type, subtype;
        long respawnTime;

        Pickup(double x, double z, String type, String subtype) {
            this.x = x;
            this.z = z;
            this.type = type;
            this.subtype = subtype;
            this.respawnTime = 0;
        }
    }

    static class Node implements Comparable<Node> {
        int x, y;
        double f, g, h;
        Node parent;

        Node(int x, int y, double g, double h, Node parent) {
            this.x = x;
            this.y = y;
            this.g = g;
            this.h = h;
            this.f = g + h;
            this.parent = parent;
        }

        @Override
        public int compareTo(Node other) {
            return Double.compare(this.f, other.f);
        }
    }

    static class Projectile {
        double x, y, z;
        double dx, dz;
        double speed;
        int damage;
        boolean active;
        boolean isSpecialAttack;

        Projectile(double x, double y, double z, double dx, double dz, double speed, int damage, boolean isSpecialAttack) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dz = dz;
            this.speed = speed;
            this.damage = damage;
            this.active = true;
            this.isSpecialAttack = isSpecialAttack;
        }

        void update(int[][] grid) {
            if (!active) return;

            // Move projectile
            x += dx * speed;
            z += dz * speed;

            // Check if projectile hit a wall
            int gridX = (int)x;
            int gridZ = (int)z;
            if (gridX < 0 || gridX >= MAP_WIDTH || gridZ < 0 || gridZ >= MAP_HEIGHT || grid[gridX][gridZ] == 1) {
                active = false;
            }
        }
    }

    static class Tyrant {
        double x, y, z, yaw, dx, dz;
        int health, armor;
        double damageReduction;
        String state;
        double stateTimer;
        double cooldown;
        double specialAttackCooldown;
        double targetX, targetZ;
        double animationTimer;
        double prevX, prevZ;
        boolean isStuck;
        String name;

        // Tyrant-specific properties
        List<Projectile> projectiles;
        boolean isChargingSpecial;
        int specialAttackRingsRemaining;

        Tyrant(double x, double z) {
            this.x = x;
            this.y = 0.5;
            this.z = z;
            this.yaw = 0;
            this.health = TYRANT_HEALTH;
            this.armor = TYRANT_ARMOR;
            this.damageReduction = TYRANT_DAMAGE_REDUCTION;
            this.state = "idle";
            this.stateTimer = 0;
            this.cooldown = 0;
            // Set initial special attack cooldown to a random value between min and max
            this.specialAttackCooldown = TYRANT_SPECIAL_MIN_COOLDOWN +
                                        Math.random() * (TYRANT_SPECIAL_MAX_COOLDOWN - TYRANT_SPECIAL_MIN_COOLDOWN);
            this.targetX = x;
            this.targetZ = z;
            this.animationTimer = 0;
            this.prevX = x;
            this.prevZ = z;
            this.isStuck = false;
            this.name = "Tyrant";
            this.projectiles = new ArrayList<>();
            this.isChargingSpecial = false;
            this.specialAttackRingsRemaining = 0;
        }

        Bitmap getCurrentFrame(Bitmap[][] tyrantSprites, Bitmap[] tyrantDeathSprites, GameView gameView) {
            try {
                // Get the appropriate sprite based on direction and state
                int direction = gameView.getSpriteDirection(yaw);

                // Special behavior: Use south sprites when looking at the human player
                if (gameView.humanPlayer != null) {
                    // Calculate angle from Tyrant to human player
                    double dx = gameView.humanPlayer.x - x;
                    double dz = gameView.humanPlayer.z - z;
                    double angleToPlayer = Math.toDegrees(Math.atan2(dz, dx));
                    angleToPlayer = (angleToPlayer % 360 + 360) % 360;

                    // Check if Tyrant is facing the human player (within 45 degrees)
                    double yawNormalized = (yaw % 360 + 360) % 360;
                    double angleDiff = Math.abs(yawNormalized - angleToPlayer);
                    if (angleDiff > 180) angleDiff = 360 - angleDiff;

                    // If facing the player, use south sprites (direction 4)
                    if (angleDiff <= 45) {
                        direction = 4; // South direction
                    }
                }

                // Validate direction is within bounds
                if (direction < 0 || direction >= 8) {
                    Log.e("GameView", "Invalid Tyrant direction: " + direction + ", using default direction 0");
                    direction = 0;
                }

                int frame = 0;

                switch (state) {
                    case "walking":
                        if (stateTimer <= 0) stateTimer = 0.4;
                        frame = (int) (stateTimer / 0.1) % 4;
                        break;
                    case "firing":
                        frame = 4;
                        break;
                    case "pain":
                        frame = 5;
                        break;
                    case "death":
                        // Calculate frame based on death animation progress
                        frame = Math.min((int) ((DEATH_FADE_DURATION - stateTimer) / (DEATH_FADE_DURATION / 9)), 8);

                        // Validate death frame is within bounds
                        if (frame < 0 || frame >= tyrantDeathSprites.length) {
                            Log.e("GameView", "Invalid Tyrant death frame: " + frame + ", using frame 0");
                            frame = 0;
                        }

                        return tyrantDeathSprites[frame];
                    case "special":
                        frame = 4; // Use firing frame for special attack
                        break;
                    default:
                        frame = 0;
                        break;
                }

                // Validate frame is within bounds
                if (frame < 0 || frame >= 6) {
                    Log.e("GameView", "Invalid Tyrant frame: " + frame + ", using frame 0");
                    frame = 0;
                }

                // Final null check
                if (tyrantSprites[direction][frame] == null) {
                    Log.e("GameView", "Null Tyrant sprite at direction " + direction + ", frame " + frame + ", using direction 0, frame 0");
                    return tyrantSprites[0][0];
                }

                return tyrantSprites[direction][frame];
            } catch (Exception e) {
                Log.e("GameView", "Error getting Tyrant frame: " + e.getMessage(), e);
                // Return first sprite as fallback
                return tyrantSprites[0][0];
            }
        }

        void fireProjectile(double targetX, double targetZ, boolean isSpecial) {
            double dx = targetX - x;
            double dz = targetZ - z;
            double dist = Math.sqrt(dx * dx + dz * dz);

            if (dist > 0) {
                dx /= dist;
                dz /= dist;

                Projectile projectile = new Projectile(
                    x, y, z,
                    dx, dz,
                    TYRANT_PROJECTILE_SPEED,
                    TYRANT_DAMAGE,
                    isSpecial
                );

                projectiles.add(projectile);
            }
        }

        // New method for firing projectiles with pre-calculated direction
        void fireSpreadProjectile(double directionX, double directionZ, boolean isSpecial) {
            // Normalize direction vector
            double mag = Math.sqrt(directionX * directionX + directionZ * directionZ);
            if (mag > 0) {
                directionX /= mag;
                directionZ /= mag;

                Projectile projectile = new Projectile(
                    x, y, z,
                    directionX, directionZ,
                    TYRANT_PROJECTILE_SPEED,
                    TYRANT_DAMAGE,
                    isSpecial
                );

                projectiles.add(projectile);
            }
        }

        void fireSpecialAttack() {
            // Fire projectiles in a ring (48 directions instead of 32)
            for (int i = 0; i < 48; i++) {
                double angle = Math.toRadians(i * 7.5); // 360 degrees / 48 = 7.5 degrees per projectile
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);

                Projectile projectile = new Projectile(
                    x, y, z,
                    dx, dz,
                    TYRANT_PROJECTILE_SPEED,
                    TYRANT_DAMAGE,
                    true
                );

                projectiles.add(projectile);
            }

            specialAttackRingsRemaining--;
            if (specialAttackRingsRemaining <= 0) {
                isChargingSpecial = false;
                state = "idle";
                // Set a random cooldown between min and max to keep players guessing
                specialAttackCooldown = TYRANT_SPECIAL_MIN_COOLDOWN +
                                       Math.random() * (TYRANT_SPECIAL_MAX_COOLDOWN - TYRANT_SPECIAL_MIN_COOLDOWN);
            }
        }
    }

    public GameView(Context context) {
        super(context);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);

        spritePaint = new Paint();
        spritePaint.setAlpha(255);

        random = new Random();

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
        density = metrics.density;
        Log.d("GameView", "Screen dimensions: width=" + screenWidth + ", height=" + screenHeight + ", density=" + density);

        // Calculate minimap size early
        float minimapSize = screenWidth * MINIMAP_SIZE_FACTOR;

        ceilingPaint = new Paint();
        ceilingPaint.setShader(new LinearGradient(0, 0, 0, screenHeight / 2,
                0xFF404040, 0xFF303030, Shader.TileMode.CLAMP));

        floorPaint = new Paint();
        floorPaint.setShader(new LinearGradient(0, screenHeight / 2, 0, screenHeight,
                0xFF202020, 0xFF151515, Shader.TileMode.CLAMP));

        wallPaint = new Paint();

        // Initialize collections
        players = new ArrayList<>();
        pickups = new ArrayList<>();
        pickupQueue = new ArrayList<>();
        playerKills.clear();
        playerDeaths.clear();

        // Initialize grid and generate map
        grid = new int[MAP_WIDTH][MAP_HEIGHT];
        generateMap();

        int minDimension = Math.min(screenWidth, screenHeight);
        float joystickRadius = minDimension / 8.0f;
        float shootButtonSize = minDimension / 12.0f;
        float switchButtonSize = minDimension / 12.0f;

        // Initialize joysticks and buttons based on orientation
        if (screenWidth > screenHeight) {
            // Landscape mode
            movementJoystick = new Joystick(0.1f * screenWidth, 0.75f * screenHeight, joystickRadius);
            lookJoystick = new Joystick(0.9f * screenWidth, 0.75f * screenHeight, joystickRadius);
            float joystickLeftEdge = lookJoystick.centerX - joystickRadius;
            float buttonCenterX = screenWidth - (screenWidth - joystickLeftEdge) / 2 + shootButtonSize;
            float buttonCenterY = 0.3f * screenHeight + shootButtonSize;
            shootButton = new RectF(buttonCenterX - shootButtonSize, buttonCenterY - shootButtonSize,
                    buttonCenterX + shootButtonSize, buttonCenterY + shootButtonSize);
            float hudMargin = 10f * density;
            float barHeight = 20f * density;
            float barSpacing = 5f * density;
            float switchCenterX = hudMargin + switchButtonSize;
            float switchCenterY = hudMargin + 2 * barHeight + 2 * barSpacing + switchButtonSize;
            switchButton = new RectF(switchCenterX - switchButtonSize, switchCenterY - switchButtonSize,
                    switchCenterX + switchButtonSize, switchCenterY + switchButtonSize);
            Log.d("GameView", "Landscape mode - Shoot button bounds: " + shootButton.toString());
        } else {
            // Portrait mode
            movementJoystick = new Joystick(0.25f * screenWidth, 0.85f * screenHeight, joystickRadius);
            lookJoystick = new Joystick(0.75f * screenWidth, 0.85f * screenHeight, joystickRadius);
            float joystickLeftEdge = lookJoystick.centerX - joystickRadius;
            float buttonCenterX = screenWidth - (screenWidth - joystickLeftEdge) / 2 + shootButtonSize;
            float buttonCenterY = 0.65f * screenHeight + shootButtonSize;
            shootButton = new RectF(buttonCenterX - shootButtonSize, buttonCenterY - shootButtonSize,
                    buttonCenterX + shootButtonSize, buttonCenterY + shootButtonSize);
            float hudMargin = 10f * density;
            float barHeight = 20f * density;
            float barSpacing = 5f * density;
            float switchCenterX = hudMargin + switchButtonSize;
            float switchCenterY = hudMargin + 2 * barHeight + 2 * barSpacing + switchButtonSize;
            switchButton = new RectF(switchCenterX - switchButtonSize, switchCenterY - switchButtonSize,
                    switchCenterX + switchButtonSize, switchCenterY + switchButtonSize);
            Log.d("GameView", "Portrait mode - Shoot button bounds: " + shootButton.toString());
        }

        // Initialize minimap paints
        if (ENABLE_MINIMAP) {
            minimapPaint = new Paint();
            minimapPaint.setColor(Color.GRAY);
            minimapPaint.setStyle(Paint.Style.STROKE);
            minimapPaint.setStrokeWidth(2f);
            playerDotPaint = new Paint();
            playerDotPaint.setColor(Color.GREEN);
            aiDotPaint = new Paint();
            aiDotPaint.setColor(Color.RED);
        }

        // Initialize flash paint
        flashPaint = new Paint();
        flashPaint.setStyle(Paint.Style.FILL);

        // Initialize timer paint
        timerPaint = new Paint();
        timerPaint.setColor(Color.WHITE);
        timerPaint.setTextSize(24 * density);
        timerPaint.setTextAlign(Paint.Align.LEFT);
        timerPaint.setTypeface(Typeface.DEFAULT_BOLD);
        timerPaint.setShadowLayer(3, 0, 0, Color.BLACK);

        // Initialize pause button
        float pauseButtonSize = 32 * density;
        pauseButtonBounds = new RectF(
            screenWidth - minimapSize - pauseButtonSize - 16 * density,
            16 * density,
            screenWidth - minimapSize - 16 * density,
            16 * density + pauseButtonSize
        );

        // Load pause button bitmap
        try {
            pauseButtonBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.pause_icon);
        } catch (Exception e) {
            Log.e("GameView", "Failed to load pause icon", e);
            pauseButtonBitmap = null;
        }

        // Initialize game timer
        gameStartTime = System.currentTimeMillis();
        timeRemainingMs = gameDurationMs;

        // Initialize players after map generation
        initializePlayers();

        // Initialize sound manager
        soundManager = new SoundManager(context);

        Log.d("GameView", "GameView initialized successfully");

        // Define exit button bounds
        float exitSize = 48 * density;
        exitButtonBounds = new RectF(16 * density, screenHeight - exitSize - 16 * density, 16 * density + exitSize, screenHeight - 16 * density);
        returnButtonBounds = new RectF(16 * density, 16 * density, 200 * density, 16 * density + 48 * density);

        // Load exit button bitmap
        try {
            exitButtonBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.exit);
        } catch (Exception e) {
            exitButtonBitmap = null;
        }
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        Resources res = getResources();
        pistolSprites = new Bitmap[5];
        pistolSprites[0] = BitmapFactory.decodeResource(res, R.drawable.pistol_0).copy(Bitmap.Config.ARGB_8888, true);
        pistolSprites[1] = BitmapFactory.decodeResource(res, R.drawable.pistol_1).copy(Bitmap.Config.ARGB_8888, true);
        pistolSprites[2] = BitmapFactory.decodeResource(res, R.drawable.pistol_2).copy(Bitmap.Config.ARGB_8888, true);
        pistolSprites[3] = BitmapFactory.decodeResource(res, R.drawable.pistol_3).copy(Bitmap.Config.ARGB_8888, true);
        pistolSprites[4] = BitmapFactory.decodeResource(res, R.drawable.pistol_4).copy(Bitmap.Config.ARGB_8888, true);
        verifySpriteDimensions(res, new String[]{"pistol_0", "pistol_1", "pistol_2", "pistol_3", "pistol_4"}, 107, 32);

        smgSprites = new Bitmap[4];
        smgSprites[0] = BitmapFactory.decodeResource(res, R.drawable.smg0).copy(Bitmap.Config.ARGB_8888, true);
        smgSprites[1] = BitmapFactory.decodeResource(res, R.drawable.smg1).copy(Bitmap.Config.ARGB_8888, true);
        smgSprites[2] = BitmapFactory.decodeResource(res, R.drawable.smg2).copy(Bitmap.Config.ARGB_8888, true);
        smgSprites[3] = BitmapFactory.decodeResource(res, R.drawable.smg3).copy(Bitmap.Config.ARGB_8888, true);
        verifySpriteDimensions(res, new String[]{"smg0", "smg1", "smg2", "smg3"}, 89, 145);

        shotgunSprites = new Bitmap[9];
        shotgunSprites[0] = BitmapFactory.decodeResource(res, R.drawable.sgun0).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[1] = BitmapFactory.decodeResource(res, R.drawable.sgun1).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[2] = BitmapFactory.decodeResource(res, R.drawable.sgun2).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[3] = BitmapFactory.decodeResource(res, R.drawable.sgun3).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[4] = BitmapFactory.decodeResource(res, R.drawable.sgun4).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[5] = BitmapFactory.decodeResource(res, R.drawable.sgun5).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[6] = BitmapFactory.decodeResource(res, R.drawable.sgun6).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[7] = BitmapFactory.decodeResource(res, R.drawable.sgun8).copy(Bitmap.Config.ARGB_8888, true);
        shotgunSprites[8] = BitmapFactory.decodeResource(res, R.drawable.dbshotgun_weapon_pickup).copy(Bitmap.Config.ARGB_8888, true);

        machinegunSprites = new Bitmap[5];
        machinegunSprites[0] = BitmapFactory.decodeResource(res, R.drawable.mg0).copy(Bitmap.Config.ARGB_8888, true);
        machinegunSprites[1] = BitmapFactory.decodeResource(res, R.drawable.mg1).copy(Bitmap.Config.ARGB_8888, true);
        machinegunSprites[2] = BitmapFactory.decodeResource(res, R.drawable.mg2).copy(Bitmap.Config.ARGB_8888, true);
        machinegunSprites[3] = BitmapFactory.decodeResource(res, R.drawable.mg3).copy(Bitmap.Config.ARGB_8888, true);
        machinegunSprites[4] = BitmapFactory.decodeResource(res, R.drawable.mg4).copy(Bitmap.Config.ARGB_8888, true);
        verifySpriteDimensions(res, new String[]{"mg0", "mg1", "mg2", "mg3", "mg4"}, 239, 122);

        enemySprites = new Bitmap[8][6];
        int[][] spriteDims = {{55, 96}, {73, 88}, {84, 89}, {70, 90}, {54, 87}, {72, 102}, {86, 89}, {73, 88}};
        int[] directionIds = {
                R.drawable.north0, R.drawable.northeast0, R.drawable.east0, R.drawable.southeast0,
                R.drawable.south0, R.drawable.southwest0, R.drawable.west0, R.drawable.northwest0
        };
        int[] fireIds = {
                R.drawable.northfire, R.drawable.northeastfire, R.drawable.eastfire, R.drawable.southeastfire,
                R.drawable.southfire, R.drawable.southwestfire, R.drawable.westfire, R.drawable.northwestfire
        };
        int[] painIds = {
                R.drawable.painnorth, R.drawable.painnortheast, R.drawable.paineast, R.drawable.painsoutheast,
                R.drawable.painsouth, R.drawable.painsouthwest, R.drawable.painwest, R.drawable.painnorthwest
        };
        String[] walkingSpriteNames = new String[32];
        int index = 0;
        for (int d = 0; d < 8; d++) {
            for (int i = 0; i < 4; i++) {
                int resId = directionIds[d] + i;
                enemySprites[d][i] = BitmapFactory.decodeResource(res, resId).copy(Bitmap.Config.ARGB_8888, true);
                walkingSpriteNames[index++] = directionIds[d] + i + "";
            }
            enemySprites[d][4] = BitmapFactory.decodeResource(res, fireIds[d]).copy(Bitmap.Config.ARGB_8888, true);
            enemySprites[d][5] = BitmapFactory.decodeResource(res, painIds[d]).copy(Bitmap.Config.ARGB_8888, true);
        }
        verifyEnemySpriteDimensions(res, walkingSpriteNames, spriteDims, 4, 55, 96);
        verifyEnemySpriteDimensions(res, new String[]{"northfire", "northeastfire", "eastfire", "southeastfire",
                "southfire", "southwestfire", "westfire", "northwestfire"}, spriteDims, 4, 55, 96);
        verifyEnemySpriteDimensions(res, new String[]{"painnorth", "painnortheast", "paineast", "painsoutheast",
                "painsouth", "painsouthwest", "painwest", "painnorthwest"}, spriteDims, 5, 55, 96);
        verifyEnemySpriteDimensions(res, new String[]{"player_death_0", "player_death_1", "player_death_2",
                "player_death_3", "player_death_4", "player_death_5"}, spriteDims, 0, 55, 96);

        String[] pickupSprites = {
                "small_health_pickup", "medium_health_pickup", "large_health_pickup",
                "small_armor_pickup", "medium_armor_pickup", "large_armor_pickup",
                "smg_pickup", "dbshotgun_pickup", "machinegun_pickup"
        };
        int[][] pickupDimensions = {
                {30, 32}, {47, 32}, {47, 32},
                {34, 32}, {58, 32}, {58, 32},
                {100, 32}, {123, 32}, {108, 32}
        };
        for (int i = 0; i < pickupSprites.length; i++) {
            verifySpriteDimensions(res, new String[]{pickupSprites[i]}, pickupDimensions[i][0], pickupDimensions[i][1]);
        }

        deathSprites = new Bitmap[6];
        deathSprites[0] = BitmapFactory.decodeResource(res, R.drawable.player_death_0).copy(Bitmap.Config.ARGB_8888, true);
        deathSprites[1] = BitmapFactory.decodeResource(res, R.drawable.player_death_1).copy(Bitmap.Config.ARGB_8888, true);
        deathSprites[2] = BitmapFactory.decodeResource(res, R.drawable.player_death_2).copy(Bitmap.Config.ARGB_8888, true);
        deathSprites[3] = BitmapFactory.decodeResource(res, R.drawable.player_death_3).copy(Bitmap.Config.ARGB_8888, true);
        deathSprites[4] = BitmapFactory.decodeResource(res, R.drawable.player_death_4).copy(Bitmap.Config.ARGB_8888, true);
        deathSprites[5] = BitmapFactory.decodeResource(res, R.drawable.player_death_5).copy(Bitmap.Config.ARGB_8888, true);

        // Load Tyrant sprites (8 directions, 6 frames per direction)
        try {
            tyrantSprites = new Bitmap[8][6];
            String[] directions = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

            // Create a default tyrant sprite to use as fallback
            Bitmap defaultTyrantSprite = null;
            int defaultResId = getResources().getIdentifier("tyrants0", "drawable", getContext().getPackageName());
            if (defaultResId != 0) {
                defaultTyrantSprite = BitmapFactory.decodeResource(res, defaultResId).copy(Bitmap.Config.ARGB_8888, true);
            } else {
                // If even the default tyrant sprite is missing, create a colored rectangle as last resort
                defaultTyrantSprite = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(defaultTyrantSprite);
                Paint paint = new Paint();
                paint.setColor(Color.RED);
                canvas.drawRect(0, 0, 64, 64, paint);
                Log.e("GameView", "Default tyrant sprite not found, using colored rectangle");
            }

            // Load walking frames (0-3)
            for (int dir = 0; dir < 8; dir++) {
                for (int frame = 0; frame < 4; frame++) {
                    int resId = getResources().getIdentifier("tyrant" + directions[dir] + frame, "drawable", getContext().getPackageName());
                    if (resId != 0) {
                        tyrantSprites[dir][frame] = BitmapFactory.decodeResource(res, resId).copy(Bitmap.Config.ARGB_8888, true);
                    } else {
                        // Use tyrant-specific fallback instead of player sprite
                        tyrantSprites[dir][frame] = defaultTyrantSprite;
                        Log.w("GameView", "Tyrant sprite not found: tyrant" + directions[dir] + frame);
                    }
                }

                // Load firing and pain frames
                int fireResId = getResources().getIdentifier("tyrant" + directions[dir] + "fire", "drawable", getContext().getPackageName());
                int painResId = getResources().getIdentifier("tyrant" + directions[dir] + "pain", "drawable", getContext().getPackageName());

                if (fireResId != 0) {
                    tyrantSprites[dir][4] = BitmapFactory.decodeResource(res, fireResId).copy(Bitmap.Config.ARGB_8888, true);
                } else {
                    // Use first frame of same direction as fallback
                    tyrantSprites[dir][4] = tyrantSprites[dir][0];
                    Log.w("GameView", "Tyrant fire sprite not found: tyrant" + directions[dir] + "fire");
                }

                if (painResId != 0) {
                    tyrantSprites[dir][5] = BitmapFactory.decodeResource(res, painResId).copy(Bitmap.Config.ARGB_8888, true);
                } else {
                    // Use first frame of same direction as fallback
                    tyrantSprites[dir][5] = tyrantSprites[dir][0];
                    Log.w("GameView", "Tyrant pain sprite not found: tyrant" + directions[dir] + "pain");
                }
            }

            // Load Tyrant death sprites
            tyrantDeathSprites = new Bitmap[9];
            for (int i = 0; i < 9; i++) {
                int resId = getResources().getIdentifier("tyrantdeath" + i, "drawable", getContext().getPackageName());
                if (resId != 0) {
                    tyrantDeathSprites[i] = BitmapFactory.decodeResource(res, resId).copy(Bitmap.Config.ARGB_8888, true);
                } else {
                    // Use tyrant-specific fallback instead of player death sprite
                    tyrantDeathSprites[i] = defaultTyrantSprite;
                    Log.w("GameView", "Tyrant death sprite not found: tyrantdeath" + i);
                }
            }

            // Verify all sprites are loaded
            for (int dir = 0; dir < 8; dir++) {
                for (int frame = 0; frame < 6; frame++) {
                    if (tyrantSprites[dir][frame] == null) {
                        tyrantSprites[dir][frame] = defaultTyrantSprite;
                        Log.e("GameView", "Null tyrant sprite detected at dir=" + dir + ", frame=" + frame + ", replaced with default");
                    }
                }
            }

            for (int i = 0; i < 9; i++) {
                if (tyrantDeathSprites[i] == null) {
                    tyrantDeathSprites[i] = defaultTyrantSprite;
                    Log.e("GameView", "Null tyrant death sprite detected at frame=" + i + ", replaced with default");
                }
            }
        } catch (Exception e) {
            Log.e("GameView", "Error loading Tyrant sprites", e);
        }

        // Initialize projectile paint
        projectilePaint = new Paint();
        projectilePaint.setColor(Color.RED);
        projectilePaint.setStyle(Paint.Style.FILL);

        generateMap();
        initializePlayers();
        spawnPickups();
        raycastData = new RaycastColumn[screenWidth];

        // Start music when the game surface is created
        soundManager.startMusic();

        running = true;
        gameThread = new Thread(this);
        gameThread.start();

        // --- In surfaceCreated, after other resource loads ---
        try {
            skyboxBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.skybox);
        } catch (Exception e) {
            skyboxBitmap = null;
        }
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        running = false;
        try {
            gameThread.join();
        } catch (InterruptedException e) {
            Log.e("GameView", "Error stopping game thread", e);
        }
        soundManager.release(); // Clean up SoundManager resources
    }


    private void generateMap() {
        final int MAX_RETRIES = 10;
        int retries = 0;

        while (retries < MAX_RETRIES) {
            grid = new int[MAP_WIDTH][MAP_HEIGHT];
            for (int x = 0; x < MAP_WIDTH; x++) {
                grid[x][0] = grid[x][MAP_HEIGHT - 1] = 1;
            }
            for (int y = 0; y < MAP_HEIGHT; y++) {
                grid[0][y] = grid[MAP_WIDTH - 1][y] = 1;
            }
            for (int x = 1; x < MAP_WIDTH - 1; x++) {
                for (int y = 1; y < MAP_HEIGHT - 1; y++) {
                    grid[x][y] = 1;
                }
            }

            int roomCount = 30;
            for (int i = 0; i < roomCount; i++) {
                int roomWidth = random.nextInt(3) + 2;
                int roomHeight = random.nextInt(3) + 2;
                int startX = random.nextInt(MAP_WIDTH - roomWidth - 2) + 1;
                int startY = random.nextInt(MAP_HEIGHT - roomHeight - 2) + 1;
                for (int x = startX; x < startX + roomWidth; x++) {
                    for (int y = startY; y < startY + roomHeight; y++) {
                        if (x >= 1 && x < MAP_WIDTH - 1 && y >= 1 && y < MAP_HEIGHT - 1) {
                            grid[x][y] = 0;
                        }
                    }
                }
            }

            Stack<int[]> stack = new Stack<>();
            stack.push(new int[]{1, 1});
            grid[1][1] = 0;
            int mazeCells = 0;
            while (!stack.isEmpty() && mazeCells < (MAP_WIDTH - 2) * (MAP_HEIGHT - 2) * 0.2) {
                int[] cell = stack.peek();
                int x = cell[0], y = cell[1];
                List<int[]> neighbors = new ArrayList<>();
                if (x >= 3 && grid[x - 2][y] == 1) neighbors.add(new int[]{x - 2, y});
                if (x < MAP_WIDTH - 3 && grid[x + 2][y] == 1) neighbors.add(new int[]{x + 2, y});
                if (y >= 3 && grid[x][y - 2] == 1) neighbors.add(new int[]{x, y - 2});
                if (y < MAP_HEIGHT - 3 && grid[x][y + 2] == 1) neighbors.add(new int[]{x, y + 2});
                if (!neighbors.isEmpty()) {
                    int[] next = neighbors.get(random.nextInt(neighbors.size()));
                    int nx = next[0], ny = next[1];
                    grid[(x + nx) / 2][(y + ny) / 2] = 0;
                    grid[nx][ny] = 0;
                    stack.push(next);
                    mazeCells++;
                } else {
                    stack.pop();
                }
            }

            for (int i = 0; i < 15; i++) {
                int centerX = random.nextInt(MAP_WIDTH - 12) + 6;
                int centerY = random.nextInt(MAP_HEIGHT - 12) + 6;
                int radius = random.nextInt(4) + 3;
                for (int x = Math.max(1, centerX - radius); x <= Math.min(MAP_WIDTH - 2, centerX + radius); x++) {
                    for (int y = Math.max(1, centerY - radius); y <= Math.min(MAP_HEIGHT - 2, centerY + radius); y++) {
                        if (Math.sqrt((x - centerX) * (x - centerX) + (y - centerY) * (y - centerY)) <= radius) {
                            grid[x][y] = 0;
                        }
                    }
                }
            }

            int emptyCount = 0;
            for (int x = 1; x < MAP_WIDTH - 1; x++) {
                for (int y = 1; y < MAP_HEIGHT - 1; y++) {
                    if (grid[x][y] == 0) emptyCount++;
                }
            }
            if (emptyCount < 0.7 * (MAP_WIDTH - 2) * (MAP_HEIGHT - 2)) {
                retries++;
                continue;
            }
            boolean[][] visited = new boolean[MAP_WIDTH][MAP_HEIGHT];
            floodFill(1, 1, visited);
            boolean isConnected = true;
            for (int x = 1; x < MAP_WIDTH - 1; x++) {
                for (int y = 1; y < MAP_HEIGHT - 1; y++) {
                    if (grid[x][y] == 0 && !visited[x][y]) {
                        isConnected = false;
                        break;
                    }
                }
                if (!isConnected) break;
            }
            if (isConnected) {
                return;
            } else {
                retries++;
            }
        }
        Log.w("GameView", "Max retries reached for map generation, using imperfect map");
    }

    private void floodFill(int x, int y, boolean[][] visited) {
        if (x < 0 || x >= MAP_WIDTH || y < 0 || y >= MAP_HEIGHT || visited[x][y] || grid[x][y] == 1)
            return;
        visited[x][y] = true;
        floodFill(x + 1, y, visited);
        floodFill(x - 1, y, visited);
        floodFill(x, y + 1, visited);
        floodFill(x, y - 1, visited);
    }

    private void initializePlayers() {
        players = new ArrayList<>();
        humanPlayer = new Player(1.5, 1.5, false);
        // Buff: Give player 120 large armor as default loadout
        humanPlayer.armor = 50;
        humanPlayer.damageReduction = 0.50;
        // Get player name from MainActivity if available
        String presetName = "You";
        if (getContext() instanceof MainActivity) {
            try {
                presetName = ((MainActivity) getContext()).getPlayerNameFromPreset();
            } catch (Exception e) {}
        }
        if (presetName != null && !presetName.isEmpty()) {
            humanPlayer.name = presetName;
        } else {
            humanPlayer.name = "You";
        }
        players.add(humanPlayer);

        // Use desiredMaxPlayers for initial AI count
        int aiCount = Math.max(0, desiredMaxPlayers - 1); // Subtract 1 for human player
        // Assign unique names to AI
        List<String> aiNames = new ArrayList<>(MatchResults.ENEMY_AI_NAMES);
        Collections.shuffle(aiNames, random);

        double[][] aiSpawns = new double[aiCount][2];
        int spawnCount = 0;
        for (int attempt = 0; attempt < 200 && spawnCount < aiCount; attempt++) {
            int x = random.nextInt(MAP_WIDTH - 6) + 3;
            int z = random.nextInt(MAP_HEIGHT - 6) + 3;
            if (grid[x][z] == 0 && isSafeSpawn(x, z)) {
                double distToPlayer = Math.sqrt((x - humanPlayer.x) * (x - humanPlayer.x) + (z - humanPlayer.z) * (z - humanPlayer.z));
                boolean tooCloseToOtherAI = false;
                for (int i = 0; i < spawnCount; i++) {
                    double dist = Math.sqrt((x - aiSpawns[i][0]) * (x - aiSpawns[i][0]) + (z - aiSpawns[i][1]) * (z - aiSpawns[i][1]));
                    if (dist < 5) {
                        tooCloseToOtherAI = true;
                        break;
                    }
                }
                if (distToPlayer > 10 && !tooCloseToOtherAI) {
                    aiSpawns[spawnCount][0] = x + 0.5;
                    aiSpawns[spawnCount][1] = z + 0.5;
                    spawnCount++;
                }
            }
        }

        for (int i = 0; i < spawnCount; i++) {
            double[] spawn = aiSpawns[i];
            Player aiPlayer = new Player(spawn[0], spawn[1], true);
            if (i < aiNames.size()) {
                aiPlayer.name = aiNames.get(i);
                } else {
                aiPlayer.name = "AI-" + (i+1);
                }
                aiPlayer.armor = 100; // Equivalent to large armor pickup
                aiPlayer.damageReduction = 0.50; // Damage reduction for large armor

                // Assign random weapon based on probabilities: Pistol 10%, SMG 30%, Shotgun 30%, Machine Gun 30%
                int weaponRoll = random.nextInt(100);
                if (weaponRoll < 10) {
                    aiPlayer.setWeaponType(WEAPON_PISTOL);
                } else if (weaponRoll < 40) {
                    aiPlayer.setWeaponType(WEAPON_SMG);
                    aiPlayer.smgMachinegunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                } else if (weaponRoll < 70) {
                    aiPlayer.setWeaponType(WEAPON_SHOTGUN);
                    aiPlayer.shotgunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                } else {
                    aiPlayer.setWeaponType(WEAPON_MACHINEGUN);
                    aiPlayer.smgMachinegunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                }

                players.add(aiPlayer);
            Log.d("GameView", "AI spawned at (" + spawn[0] + ", " + spawn[1] + ") with weapon type: " + aiPlayer.getWeaponType() + ", name: " + aiPlayer.name);
            }
        // Initialize kill and death counts
        playerKills.clear();
        playerDeaths.clear();
        for (Player player : players) {
            playerKills.put(player, 0);
            playerDeaths.put(player, 0);
        }
    }



    private boolean isSafeSpawn(int x, int z) {
        if (x < 1 || x >= MAP_WIDTH - 1 || z < 1 || z >= MAP_HEIGHT - 1) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (grid[x + dx][z + dz] == 1) return false;
            }
        }
        return true;
    }

    @Override
    public void run() {
        while (running) {
            if (!holder.getSurface().isValid()) {
                continue;
            }

            // Update game timer
            long now = System.currentTimeMillis();
            timeRemainingMs = Math.max(0, Math.max(MIN_GAME_DURATION_MS, gameDurationMs) - (now - gameStartTime));

        long lastTime = System.nanoTime();
        double deltaTime = 0;
        long frameTime = 16_666_667L;
        while (running) {
            long currentTime = System.nanoTime();
            deltaTime += (currentTime - lastTime) / 1_000_000_000.0 / (1.0 / 60.0);
            lastTime = currentTime;

            if (deltaTime >= 1) {
                    // Update timer here as well to ensure it's updated every frame
                    now = System.currentTimeMillis();
                    timeRemainingMs = Math.max(0, Math.max(MIN_GAME_DURATION_MS, gameDurationMs) - (now - gameStartTime));

                update();
                render();
                deltaTime--;
            }

            long elapsedTime = System.nanoTime() - currentTime;
            long sleepTime = (frameTime - elapsedTime) / 1_000_000L;
            if (sleepTime > 0) {
                try {
                    Thread.sleep(sleepTime);
                } catch (InterruptedException e) {
                    Log.e("GameView", "Sleep interrupted", e);
                    }
                }
            }
        }
    }

    private void update() {
        double yawRad = Math.toRadians(humanPlayer.yaw);
        double cosYaw = Math.cos(yawRad);
        double sinYaw = Math.sin(yawRad);
        double moveX = movementJoystick.dx;
        double moveZ = movementJoystick.dz;

        double forwardDx = cosYaw * moveZ;
        double forwardDz = sinYaw * moveZ;
        double strafeDx = -sinYaw * moveX;
        double strafeDz = cosYaw * moveX;

        humanPlayer.dx = forwardDx + strafeDx;
        humanPlayer.dz = forwardDz + strafeDz;

        humanPlayer.yaw = (humanPlayer.yaw + lookJoystick.dx * PLAYER_ROTATION) % 360;
        if (humanPlayer.yaw < 0) humanPlayer.yaw += 360;
        updatePlayer(humanPlayer);

        for (Player p : players) {
            if (p.isAI) {
                updateAI(p);
            }
            if (p.cooldown > 0) {
                p.cooldown -= 1.0 / 60.0;
                if (p.cooldown < 0) p.cooldown = 0;
            }
            if (p.animationTimer > 0) {
                p.animationTimer -= 1.0 / 60.0;
                if (p.animationTimer < 0) p.animationTimer = 0;
            }
        }

        for (Player p : players) {
            p.stateTimer -= 1.0 / 60.0;
            if (p.stateTimer <= 0) {
                if (p.state.equals("pain")) {
                    p.state = "idle";
                    if (p == humanPlayer) soundManager.resetPlayerSoundStates(false);
                } else if (p.state.equals("death")) {
                    // During boss phase, AI players despawn after 10 seconds
                    if (isBossPhaseActive && p.isAI) {
                        // Initialize despawn timer when AI player dies during boss phase
                        if (p.despawnTimer == 0) {
                            p.despawnTimer = 10.0; // 10 seconds despawn timer
                        }

                        // Decrement despawn timer
                        p.despawnTimer -= 1.0 / 60.0;

                        // If despawn timer reaches zero, mark player as despawned but keep in players list for leaderboard
                        if (p.despawnTimer <= 0) {
                            p.state = "despawned"; // Mark as despawned instead of removing
                            p.stateTimer = 0;
                        }
                    } else if (!isBossPhaseActive || !p.isAI) {
                        // Normal respawn behavior for human player or outside boss phase
                        // During boss phase, human player should go to pause menu instead of respawning
                        if (isBossPhaseActive && !p.isAI) {
                            // Human player died during boss phase - send to pause menu
                            showPauseMenu = true;
                        } else {
                            respawnPlayer(p);
                        }
                    }
                } else if (p.state.equals("respawn_cooldown")) {
                    double[][] spawns;
                    if (p.isAI) {
                        spawns = new double[][]{{5.5, 5.5}, {40.5, 5.5}, {5.5, 40.5}, {40.5, 40.5}, {20.5, 20.5}, {30.5, 10.5}, {10.5, 30.5}};
                    } else {
                        spawns = new double[][]{{1.5, 1.5}, {1.5, 48.5}, {48.5, 1.5}, {48.5, 48.5}};
                    }

                    boolean spawned = false;
                    for (int attempt = 0; attempt < 50 && !spawned; attempt++) {
                        int idx = random.nextInt(spawns.length);
                        double spawnX = spawns[idx][0];
                        double spawnZ = spawns[idx][1];
                        int mapX = (int) spawnX;
                        int mapZ = (int) spawnZ;
                        if (isSafeSpawn(mapX, mapZ)) {
                            boolean tooClose = false;
                            for (Player other : players) {
                                if (other == p) continue;
                                double dist = Math.sqrt((spawnX - other.x) * (spawnX - other.x) + (spawnZ - other.z) * (spawnZ - other.z));
                                if (dist < 2.0) {
                                    tooClose = true;
                                    break;
                                }
                            }
                            if (!tooClose) {
                                p.x = spawnX;
                                p.z = spawnZ;
                                spawned = true;
                            }
                        }
                    }

                    if (!spawned) {
                        for (int attempt = 0; attempt < 100 && !spawned; attempt++) {
                            int mapX = random.nextInt(MAP_WIDTH - 2) + 1;
                            int mapZ = random.nextInt(MAP_HEIGHT - 2) + 1;
                            if (isSafeSpawn(mapX, mapZ)) {
                                boolean tooClose = false;
                                for (Player other : players) {
                                    if (other == p) continue;
                                    double dist = Math.sqrt((mapX + 0.5 - other.x) * (mapX + 0.5 - other.x) + (mapZ + 0.5 - other.z) * (mapZ + 0.5 - other.z));
                                    if (dist < 2.0) {
                                        tooClose = true;
                                        break;
                                    }
                                }
                                if (!tooClose) {
                                    p.x = mapX + 0.5;
                                    p.z = mapZ + 0.5;
                                    spawned = true;
                                }
                            }
                        }
                    }

                    if (!spawned) {
                        p.x = p.isAI ? 5.5 : 1.5;
                        p.z = p.isAI ? 5.5 : 1.5;
                    }

                    p.health = 100;
                    if (p.isAI) {
                        // AI respawns with full armor and scaled damage reduction
                        p.armor = 100;
                        updateAIDamageReduction(p);
                    } else {
                        // Human player respawns with buffed large armor
                        p.armor = 120;
                        p.damageReduction = 0.50;
                    }
                    p.state = "idle";
                    p.stateTimer = 0;

                    if (p.isAI) {
                        // Assign random weapon for AI on respawn: Pistol 10%, SMG 30%, Shotgun 30%, Machine Gun 30%
                        int weaponRoll = random.nextInt(100);
                        if (weaponRoll < 10) {
                            p.setWeaponType(WEAPON_PISTOL);
                            p.smgMachinegunAmmo = 0;
                            p.shotgunAmmo = 0;
                        } else if (weaponRoll < 40) {
                            p.setWeaponType(WEAPON_SMG);
                            p.smgMachinegunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                            p.shotgunAmmo = 0;
                        } else if (weaponRoll < 70) {
                            p.setWeaponType(WEAPON_SHOTGUN);
                            p.smgMachinegunAmmo = 0;
                            p.shotgunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                        } else {
                            p.setWeaponType(WEAPON_MACHINEGUN);
                            p.smgMachinegunAmmo = Integer.MAX_VALUE; // Unlimited ammo
                            p.shotgunAmmo = 0;
                        }
                        Log.d("GameView", "AI respawned at (" + p.x + ", " + p.z + ") with weapon type: " + p.getWeaponType());
                    } else {
                        // Human player always respawns with pistol
                        p.setWeaponType(WEAPON_PISTOL);
                        p.smgMachinegunAmmo = 0;
                        p.shotgunAmmo = 0;
                    }

                    // Reset sound states after respawn
                    if (p == humanPlayer) {
                        soundManager.resetPlayerSoundStates(true);
                    }
                } else if (p.state.equals("firing")) {
                    p.state = "cooldown";
                    p.stateTimer = getWeaponCooldown(p.weaponType);
                } else if (p.state.equals("walking")) {
                    p.state = "idle";
                }
            }
        }

        // Prevent shooting if the human player is in the "death" or "respawn_cooldown" state
        if (!humanPlayer.state.equals("death") && !humanPlayer.state.equals("respawn_cooldown") && touchedShootButton && humanPlayer.cooldown <= 0) {
            if (!humanPlayer.state.equals("firing")) {
                // Find closest visible target
                Player closestTarget = null;
                double minDistance = Double.MAX_VALUE;
                for (Player p : players) {
                    if (p != humanPlayer && isVisible(humanPlayer, p)) {
                        double dist = Math.sqrt((p.x - humanPlayer.x) * (p.x - humanPlayer.x) + (p.z - humanPlayer.z) * (p.z - humanPlayer.z));
                        if (dist < minDistance) {
                            minDistance = dist;
                            closestTarget = p;
                        }
                    }
                }

                // Check if Tyrant is visible and closer than the closest AI player
                if (tyrantSpawned && tyrant != null && !tyrant.state.equals("death")) {
                    if (isVisible(humanPlayer, tyrant.x, tyrant.z)) {
                        double tyrantDist = Math.sqrt((tyrant.x - humanPlayer.x) * (tyrant.x - humanPlayer.x) +
                                                    (tyrant.z - humanPlayer.z) * (tyrant.z - humanPlayer.z));
                        if (closestTarget == null || tyrantDist < minDistance) {
                            // Check if Tyrant is within weapon range
                            double weaponRange = getWeaponRange(humanPlayer.getWeaponType());
                            if (tyrantDist <= weaponRange) {
                                // Target is within range, set firing state
                                humanPlayer.state = "firing";
                                humanPlayer.stateTimer = getWeaponFiringDuration(humanPlayer.weaponType);
                                fireWeapon(humanPlayer, null); // null will make it target Tyrant
                                return;
                            }
                        }
                    }
                }

                // Check if closest AI target is within weapon range
                if (closestTarget != null) {
                    double weaponRange = getWeaponRange(humanPlayer.getWeaponType());
                    if (minDistance <= weaponRange) {
                        // Target is within range, set firing state
                        humanPlayer.state = "firing";
                        humanPlayer.stateTimer = getWeaponFiringDuration(humanPlayer.weaponType);
                        fireWeapon(humanPlayer, closestTarget);
                    }
                }
            }
        } else if (!touchedShootButton && humanPlayer.state.equals("firing")) {
            humanPlayer.state = "cooldown";
            humanPlayer.stateTimer = getWeaponCooldown(humanPlayer.weaponType);
        }

        handleRespawn();

        // Update Tyrant boss if spawned
        if (tyrantSpawned && tyrant != null) {
            updateTyrant();
        }

        // Update blood particles
        updateBloodParticles();
    }

    /**
     * Updates the Tyrant boss AI and projectiles
     */
    private void updateTyrant() {
        if (!tyrantSpawned || tyrant == null) return;

        // Update Tyrant state timers
        if (tyrant.stateTimer > 0) {
            tyrant.stateTimer -= 0.016; // Assuming 60 FPS
        }

        // Update Tyrant cooldowns
        if (tyrant.cooldown > 0) {
            tyrant.cooldown -= 0.016;
        }

        if (tyrant.specialAttackCooldown > 0) {
            tyrant.specialAttackCooldown -= 0.016;
        }

        // Update Tyrant projectiles
        for (int i = tyrant.projectiles.size() - 1; i >= 0; i--) {
            Projectile p = tyrant.projectiles.get(i);
            p.update(grid);

            // Check for projectile collisions with ALL players (AI and human)
            // First check AI players
            for (Player player : players) {
                if (player.state.equals("death") || player.state.equals("despawned")) continue;

                double dx = player.x - p.x;
                double dz = player.z - p.z;
                double distance = Math.sqrt(dx * dx + dz * dz);

                if (distance < 1.0) { // Increased hit radius for AI players from 0.5 to 1.0
                    // Apply damage to player - reduced damage for human player, normal for AI
                    int damage = (player == humanPlayer) ? 40 : TYRANT_DAMAGE;
                    applyDamageToPlayer(player, damage);

                    // Play contact sound
                    soundManager.playTyrantContactSound(humanPlayer.x, humanPlayer.z, p.x, p.z);

                    // Deactivate projectile
                    p.active = false;
                    break;
                }
            }

            // Check for projectile collision with human player (if projectile is still active)
            if (p.active && !humanPlayer.state.equals("death")) {
                double dx = humanPlayer.x - p.x;
                double dz = humanPlayer.z - p.z;
                double distance = Math.sqrt(dx * dx + dz * dz);

                if (distance < 0.5) { // Hit radius
                    // Only apply damage if player is not invincible
                    if (!isPlayerInvincible) {
                        // Apply reduced damage to human player (20 instead of 80)
                        applyDamageToPlayer(humanPlayer, 20);
                    }

                    // Always play contact sound (even if invincible)
                    soundManager.playTyrantContactSound(humanPlayer.x, humanPlayer.z, p.x, p.z);

                    // Deactivate projectile
                    p.active = false;
                }
            }

            // Remove inactive projectiles
            if (!p.active) {
                tyrant.projectiles.remove(i);
            }
        }

        // Handle Tyrant states
        try {
            if (tyrant == null) {
                return;
            }

            switch (tyrant.state) {
                case "death":
                    if (tyrant.stateTimer <= 0) {
                        tyrantSpawned = false;
                        tyrant = null;
                    }
                    break;

                case "pain":
                    if (tyrant.stateTimer <= 0) {
                        tyrant.state = "idle";
                    }
                    break;

                case "firing":
                    if (tyrant.stateTimer <= 0) {
                        tyrant.state = "idle";
                    }
                    break;

                case "special":
                    if (tyrant.isChargingSpecial) {
                        if (tyrant.stateTimer <= 0) {
                            // Fire special attack
                            tyrant.fireSpecialAttack();

                            // Check if we have more rings to fire
                            if (tyrant.specialAttackRingsRemaining > 0) {
                                // Set timer for next ring
                                tyrant.stateTimer = 0.2; // Small delay between rings
                            } else {
                                // Special attack is complete, return to idle state
                                tyrant.state = "idle";
                            }
                        }
                    }
                    break;

                case "idle":
                case "walking":
                    updateTyrantAI();
                    break;

                default:
                    // Handle unknown state
                    Log.w("GameView", "Unknown Tyrant state: " + tyrant.state);
                    tyrant.state = "idle";
                    break;
            }
        } catch (Exception e) {
            Log.e("GameView", "Error handling Tyrant state: " + e.getMessage(), e);
        }
    }

    /**
     * Updates the Tyrant's AI behavior
     */
    private void updateTyrantAI() {
        // Find closest AI player
        Player closestAIPlayer = null;
        double minAIDistance = Double.MAX_VALUE;

        for (Player p : players) {
            if (p.state.equals("death") || p.state.equals("despawned") || p == humanPlayer) continue; // Skip dead/despawned players and human player
            if (!p.isAI) continue; // Skip non-AI players (ensure we only target AI players)

            double dx = p.x - tyrant.x;
            double dz = p.z - tyrant.z;
            double distance = Math.sqrt(dx * dx + dz * dz);

            // Only consider AI players within 50 units range (increased from 40)
            if (distance <= 50.0 && distance < minAIDistance) {
                minAIDistance = distance;
                closestAIPlayer = p;
            }
        }

        // Check human player
        Player humanTarget = null;
        double humanDistance = Double.MAX_VALUE;

        // Only target human player if they're not invisible or dead
        if (!humanPlayer.state.equals("death") && !isPlayerInvisible) {
            double dx = humanPlayer.x - tyrant.x;
            double dz = humanPlayer.z - tyrant.z;
            double distance = Math.sqrt(dx * dx + dz * dz);

            // Only consider human player within 50 units range (increased from 40)
            if (distance <= 50.0) {
                humanDistance = distance;
                humanTarget = humanPlayer;
            }
        }

        // Determine target with 50/50 coin flip between human and AI
        Player closestPlayer = null;
        double minDistance = Double.MAX_VALUE;

        if (closestAIPlayer != null && humanTarget != null) {
            // Both human and AI players are available - do a 50/50 coin flip
            if (random.nextBoolean()) {
                closestPlayer = closestAIPlayer;
                minDistance = minAIDistance;
            } else {
                closestPlayer = humanTarget;
                minDistance = humanDistance;
            }
        } else if (closestAIPlayer != null) {
            // Only AI player is available
            closestPlayer = closestAIPlayer;
            minDistance = minAIDistance;
        } else if (humanTarget != null) {
            // Only human player is available
            closestPlayer = humanTarget;
            minDistance = humanDistance;
        }

        // If no target found, return
        if (closestPlayer == null) return;

        // Update Tyrant's facing direction
        double dx = closestPlayer.x - tyrant.x;
        double dz = closestPlayer.z - tyrant.z;
        tyrant.yaw = Math.toDegrees(Math.atan2(dz, dx));
        tyrant.yaw = (tyrant.yaw % 360 + 360) % 360;

        // Check if special attack is ready
        if (tyrant.specialAttackCooldown <= 0) {
            // Always use special attack when cooldown is ready (100% chance)
            // Start charging special attack
            tyrant.state = "special";
            tyrant.isChargingSpecial = true;
            tyrant.stateTimer = TYRANT_SPECIAL_CHARGE_TIME;
            tyrant.specialAttackRingsRemaining = 3 + random.nextInt(6); // 3-8 rings (modified from 2-8)

            // Play special attack sound
            soundManager.playTyrantSpecialSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);
            return;
        }

        // Regular attack logic - balanced fire rate for steady stream of projectiles
        if (tyrant.cooldown <= 0) {
            // Fire at target
            tyrant.state = "firing";
            tyrant.stateTimer = 0.25; // Increased from 0.1 to 0.25 for more balanced firing animation
            tyrant.cooldown = 0.4;    // Increased from 0.1 to 0.4 for steady stream instead of extreme rapid fire

            // Fire multiple projectiles in a spread pattern (5 projectiles)
            // Main projectile aimed directly at target
            tyrant.fireProjectile(closestPlayer.x, closestPlayer.z, false);

            // Four additional projectiles with spread (15 and 30 degrees to each side)
            // Calculate the angle to the target
            double angleToTarget = Math.atan2(closestPlayer.z - tyrant.z, closestPlayer.x - tyrant.x);

            // Fire projectile with +15 degree spread
            double spreadAngle1 = angleToTarget + Math.toRadians(15);
            double spreadDx1 = Math.cos(spreadAngle1);
            double spreadDz1 = Math.sin(spreadAngle1);
            tyrant.fireSpreadProjectile(spreadDx1, spreadDz1, false);

            // Fire projectile with -15 degree spread
            double spreadAngle2 = angleToTarget - Math.toRadians(15);
            double spreadDx2 = Math.cos(spreadAngle2);
            double spreadDz2 = Math.sin(spreadAngle2);
            tyrant.fireSpreadProjectile(spreadDx2, spreadDz2, false);

            // Fire projectile with +30 degree spread
            double spreadAngle3 = angleToTarget + Math.toRadians(30);
            double spreadDx3 = Math.cos(spreadAngle3);
            double spreadDz3 = Math.sin(spreadAngle3);
            tyrant.fireSpreadProjectile(spreadDx3, spreadDz3, false);

            // Fire projectile with -30 degree spread
            double spreadAngle4 = angleToTarget - Math.toRadians(30);
            double spreadDx4 = Math.cos(spreadAngle4);
            double spreadDz4 = Math.sin(spreadAngle4);
            tyrant.fireSpreadProjectile(spreadDx4, spreadDz4, false);

            // Play attack sound
            soundManager.playTyrantAttackSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);
        }

        // Movement logic - smart pathfinding toward target
        // Only change state if not in special attack mode
        if (!tyrant.state.equals("special")) {
            tyrant.state = "walking";
        }

        // Calculate movement direction - walking tank speed vs human player, nerfed speed vs AI
        double moveSpeed;

        if (closestPlayer == humanPlayer) {
            // Walking tank speed when targeting human player - slow but intimidating
            moveSpeed = PLAYER_SPEED * 0.6; // 60% of player speed - walking tank behavior
        } else {
            // Nerfed speed when targeting AI players (reduced from 100% to 70%)
            moveSpeed = PLAYER_SPEED * 0.7; // 70% speed when chasing AI players
        }

        // Don't move if in special attack mode
        if (tyrant.state.equals("special")) {
            return; // Skip movement while firing special attack
        }

        // Smart pathfinding - check if target is visible first
        boolean targetVisible = isVisible(tyrant, closestPlayer.x, closestPlayer.z);
        boolean moved = false;

        // Only use direct movement for AI players (aggressive chase)
        // Human players always use A* pathfinding for fair gameplay
        if (targetVisible && minDistance > 3.0 && closestPlayer != humanPlayer) {
            // Target is visible and not too close - try direct movement (AI players only)
            double normalizedDx = dx / minDistance;
            double normalizedDz = dz / minDistance;
            double newX = tyrant.x + normalizedDx * moveSpeed;
            double newZ = tyrant.z + normalizedDz * moveSpeed;

            if (isValidMove(newX, newZ, null)) {
                tyrant.x = newX;
                tyrant.z = newZ;
                moved = true;
            }
        }

        if (!moved) {
            // Use A* pathfinding for smarter navigation around obstacles
            int tyrantX = (int) tyrant.x;
            int tyrantZ = (int) tyrant.z;
            int targetX = (int) closestPlayer.x;
            int targetZ = (int) closestPlayer.z;

            // Try pathfinding to target
            List<Node> path = findPath(tyrantX, tyrantZ, targetX, targetZ);

            if (path != null && path.size() > 1) {
                // Follow the path
                Node nextNode = path.get(1); // Get next step in path
                double pathDx = (nextNode.x + 0.5) - tyrant.x;
                double pathDz = (nextNode.y + 0.5) - tyrant.z;
                double pathMag = Math.sqrt(pathDx * pathDx + pathDz * pathDz);

                if (pathMag > 0) {
                    double newX = tyrant.x + (pathDx / pathMag) * moveSpeed;
                    double newZ = tyrant.z + (pathDz / pathMag) * moveSpeed;

                    if (isValidMove(newX, newZ, null)) {
                        tyrant.x = newX;
                        tyrant.z = newZ;
                        moved = true;
                    }
                }
            }
        }

        if (!moved) {
            // Fallback: improved obstacle avoidance
            // Try moving only along X axis
            double normalizedDx = dx / minDistance;
            double normalizedDz = dz / minDistance;
            double newX = tyrant.x + normalizedDx * moveSpeed;
            double newZ = tyrant.z + normalizedDz * moveSpeed;

            if (isValidMove(newX, tyrant.z, null)) {
                tyrant.x = newX;
                moved = true;
            }
            // Try moving only along Z axis
            else if (isValidMove(tyrant.x, newZ, null)) {
                tyrant.z = newZ;
                moved = true;
            }
            // Smart directional search - prioritize directions toward target
            else {
                double targetAngle = Math.atan2(dz, dx);
                double[] searchAngles = new double[8];

                // Prioritize angles closer to target direction
                for (int i = 0; i < 8; i++) {
                    double baseAngle = Math.toRadians(i * 45);
                    double angleDiff = Math.abs(targetAngle - baseAngle);
                    if (angleDiff > Math.PI) angleDiff = 2 * Math.PI - angleDiff;
                    searchAngles[i] = angleDiff; // Lower values = closer to target
                }

                // Sort angles by proximity to target direction
                Integer[] indices = {0, 1, 2, 3, 4, 5, 6, 7};
                java.util.Arrays.sort(indices, (a, b) -> Double.compare(searchAngles[a], searchAngles[b]));

                // Try directions in order of preference
                for (int idx : indices) {
                    double angle = Math.toRadians(idx * 45);
                    double testDx = Math.cos(angle) * moveSpeed;
                    double testDz = Math.sin(angle) * moveSpeed;
                    double testX = tyrant.x + testDx;
                    double testZ = tyrant.z + testDz;

                    if (isValidMove(testX, testZ, null)) {
                        tyrant.x = testX;
                        tyrant.z = testZ;
                        moved = true;
                        break;
                    }
                }
            }
        }

        // Play walk sound occasionally if moved
        if (moved && random.nextDouble() < 0.05) {
            soundManager.playTyrantWalkSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);
        }

        // Only go idle if very close to target (for attacking)
        if (minDistance < 2) {
            tyrant.state = "idle";
        }
    }

    private void updatePlayer(Player p) {
        if (p.state.equals("pain") || p.state.equals("death")) return;

        double newX = p.x + p.dx * PLAYER_SPEED;
        double newZ = p.z + p.dz * PLAYER_SPEED;
        boolean moved = false;

        if (isValidMove(newX, newZ, p)) {
            p.x = newX;
            p.z = newZ;
            moved = true;
        } else {
            // Try moving along X axis only
            if (isValidMove(newX, p.z, p)) {
                p.x = newX;
                moved = true;
            }
            // Try moving along Z axis only
            if (isValidMove(p.x, newZ, p)) {
                p.z = newZ;
                moved = true;
            }
        }

        // Only update state to walking if actually moved
        if (!p.state.equals("firing") && !p.state.equals("pain") && !p.state.equals("death")) {
            p.state = (moved && (p.dx * p.dx + p.dz * p.dz > 0)) ? "walking" : "idle";
            if (p.state.equals("walking") && p.stateTimer <= 0) {
                p.stateTimer = 0.4;
            }
        }
    }

    private List<Node> findPath(int startX, int startY, int targetX, int targetY) {
        PriorityQueue<Node> openSet = new PriorityQueue<>();
        HashSet<String> closedSet = new HashSet<>();
        Node start = new Node(startX, startY, 0, Math.sqrt((targetX - startX) * (targetX - startX) + (targetY - startY) * (targetY - startY)), null);
        openSet.add(start);

        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};

        while (!openSet.isEmpty()) {
            Node current = openSet.poll();
            String key = current.x + "," + current.y;
            if (closedSet.contains(key)) continue;
            closedSet.add(key);

            if (current.x == targetX && current.y == targetY) {
                List<Node> path = new ArrayList<>();
                while (current != null) {
                    path.add(current);
                    current = current.parent;
                }
                Collections.reverse(path);
                return path;
            }

            for (int i = 0; i < 4; i++) {
                int newX = current.x + dx[i];
                int newY = current.y + dy[i];
                if (newX >= 0 && newX < MAP_WIDTH && newY >= 0 && newY < MAP_HEIGHT && grid[newX][newY] == 0) {
                    String newKey = newX + "," + newY;
                    if (!closedSet.contains(newKey)) {
                        double g = current.g + 1;
                        double h = Math.sqrt((targetX - newX) * (targetX - newX) + (targetY - newY) * (targetY - newY));
                        Node neighbor = new Node(newX, newY, g, h, current);
                        openSet.add(neighbor);
                    }
                }
            }
        }
        return null;
    }

    // Update updateAI to handle new weapons (replace the existing method)
    private void updateAI(Player p) {
        if (p.state.equals("pain") || p.state.equals("death") || p.state.equals("despawned")) return;

        p.prevX = p.x;
        p.prevZ = p.z;

        // During boss phase, AI behavior changes to focus on the boss
        if (isBossPhaseActive && tyrantSpawned && tyrant != null) {
            updateAIBossPhase(p);
            return;
        }

        Player target = null;
        Player closestAI = null;
        Player humanTarget = null;
        double minAIDistance = Double.MAX_VALUE;
        double humanDistance = Double.MAX_VALUE;
        boolean humanVisible = false;
        boolean otherAIVisible = false;

        // Find closest visible AI and check if human player is visible
        for (Player other : players) {
            if (other != p && isVisible(p, other)) {
                double dist = Math.sqrt((other.x - p.x) * (other.x - p.x) + (other.z - p.z) * (other.z - p.z));

                if (other == humanPlayer) {
                    humanVisible = true;
                    humanTarget = other;
                    humanDistance = dist;
                } else if (other.isAI) {
                    otherAIVisible = true;
                    if (dist < minAIDistance) {
                        minAIDistance = dist;
                        closestAI = other;
                    }
                }
            }
        }

        // Determine target based on visibility and coin toss
        if (humanVisible && otherAIVisible) {
            // Both human and other AI are visible - do coin toss (60% AI, 40% human)
            if (random.nextDouble() < 0.6) {
                // Target closest AI
                target = closestAI;
            } else {
                // Target human player
                target = humanTarget;
            }
        } else if (humanVisible) {
            // Only human is visible
            target = humanTarget;
        } else if (otherAIVisible) {
            // Only other AI are visible
            target = closestAI;
        }

        // AI movement/decision logic
        if (target != null) {
            int targetX = (int) target.x;
            int targetY = (int) target.z;
            int pX = (int) p.x;
            int pY = (int) p.z;
            double distanceToTarget = Math.sqrt((target.x - p.x) * (target.x - p.x) + (target.z - p.z) * (target.z - p.z));

            double facingDx = target.x - p.x;
            double facingDz = target.z - p.z;
            p.yaw = Math.toDegrees(Math.atan2(facingDz, facingDx));
            p.yaw = (p.yaw % 360 + 360) % 360;

            // Reset movement values
            p.dx = 0;
            p.dz = 0;

            // Calculate tactical values
            double healthRatio = p.health / 100.0;
            double armorRatio = p.armor / 100.0;
            double targetHealthRatio = target.health / 100.0;
            double aggressiveScore = (healthRatio * 0.4 + armorRatio * 0.6) * (1.0 + (1.0 - targetHealthRatio) * 0.5);

            // Get weapon's actual maximum range
            double maxRange = getWeaponRange(p.getWeaponType());
            double optimalRange = maxRange * 0.5;
            double minRange = maxRange * 0.25;
            double firingProbability = 0.05; // Base probability

            // --- Weapon-specific tactical behavior ---
            switch (p.getWeaponType()) {
                case WEAPON_SHOTGUN:
                    // Shotgun: S-tier, very aggressive if healthy, wants close range
                    if (aggressiveScore >= 0.7) {
                        optimalRange = 8.0;
                        minRange = 4.0;
                        firingProbability = 0.35;
                    } else if (aggressiveScore >= 0.4) {
                        optimalRange = 13.0;
                        minRange = 8.0;
                        firingProbability = 0.18;
                    } else {
                        optimalRange = 18.0;
                        minRange = 13.0;
                        firingProbability = 0.10;
                    }
                    break;
                case WEAPON_SMG:
                    // SMG: A-tier, aggressive at close/medium, rapid fire
                    if (distanceToTarget <= 10.0) {
                        optimalRange = 7.0;
                        minRange = 3.0;
                        firingProbability = 0.35;
                    } else if (distanceToTarget <= 20.0) {
                        optimalRange = 15.0;
                        minRange = 8.0;
                        firingProbability = 0.22;
                    } else {
                        optimalRange = 18.0;
                        minRange = 10.0;
                        firingProbability = 0.10;
                    }
                    break;
                case WEAPON_MACHINEGUN:
                    // Machine Gun: A-tier, prefers longer range, sustained fire
                    if (distanceToTarget <= 20.0) {
                        optimalRange = 15.0;
                        minRange = 8.0;
                        firingProbability = 0.32;
                    } else {
                        optimalRange = 30.0;
                        minRange = 15.0;
                        firingProbability = 0.22;
                    }
                    break;
                default: // WEAPON_PISTOL
                    // Pistol: B-tier, balanced, less aggressive
                    optimalRange = 12.0;
                    minRange = 8.0;
                    firingProbability = 0.12;
                    if (target.state.equals("pain")) {
                        optimalRange = 8.0;
                        firingProbability *= 1.5;
                            }
                    break;
            }

            // If target is in pain/cooldown, AI is more aggressive
            if (target.state.equals("pain") || target.state.equals("cooldown")) {
                optimalRange *= 0.7;
                firingProbability *= 1.5;
            }

            // Lower aggression if targeting the human player only
            if (target == humanPlayer) {
                firingProbability *= PLAYER_AGGRESSION_MULTIPLIER;
            }

            // --- Movement behavior ---
            if (p.health < 40) {
                // Low health: AI still seeks fights, but will strafe more and avoid direct approach
                double retreatDx = p.x - target.x;
                double retreatDz = p.z - target.z;
                double mag = Math.sqrt(retreatDx * retreatDx + retreatDz * retreatDz);
                if (mag > 0) {
                    // Strafe instead of full retreat
                double strafeAngle = Math.toRadians(p.yaw + 90 * (random.nextDouble() > 0.5 ? 1 : -1));
                    double strafeMult = 0.5;
                    p.dx = Math.cos(strafeAngle) * strafeMult;
                    p.dz = Math.sin(strafeAngle) * strafeMult;
                }
            } else if (distanceToTarget > optimalRange) {
                // Move closer to target
                List<Node> path = findPath(pX, pY, targetX, targetY);
                if (path != null && path.size() > 1) {
                    Node nextNode = path.get(1);
                    double moveDx = nextNode.x + 0.5 - p.x;
                    double moveDz = nextNode.y + 0.5 - p.z;
                    double mag = Math.sqrt(moveDx * moveDx + moveDz * moveDz);
                    if (mag > 0) {
                        double speedMult = (p.getWeaponType() == WEAPON_SHOTGUN && aggressiveScore > 0.7) ? 0.7 : 0.5;
                        p.dx = moveDx / mag * speedMult;
                        p.dz = moveDz / mag * speedMult;
                    }
                }
            } else if (distanceToTarget < minRange) {
                // Too close: back up or strafe
                double retreatDx = p.x - target.x;
                double retreatDz = p.z - target.z;
                double mag = Math.sqrt(retreatDx * retreatDx + retreatDz * retreatDz);
                if (mag > 0) {
                    double strafeAngle = Math.toRadians(p.yaw + 90 * (random.nextDouble() > 0.5 ? 1 : -1));
                    double strafeMult = 0.4;
                    p.dx = Math.cos(strafeAngle) * strafeMult + (retreatDx / mag * 0.2);
                    p.dz = Math.sin(strafeAngle) * strafeMult + (retreatDz / mag * 0.2);
                }
            } else {
                // At good range: strafe and pressure
                double strafeAngle = Math.toRadians(p.yaw + 90 * (random.nextDouble() > 0.5 ? 1 : -1));
                double strafeMult = (p.getWeaponType() == WEAPON_MACHINEGUN) ? 0.3 : 0.4;
                p.dx = Math.cos(strafeAngle) * strafeMult;
                p.dz = Math.sin(strafeAngle) * strafeMult;
            }

            // --- Firing logic ---
            if (distanceToTarget <= maxRange && isVisible(p, target)) {
                if (p.cooldown <= 0 && random.nextDouble() < firingProbability) {
                fireWeapon(p, target);
                    // For rapid-fire weapons, keep firing if in optimal range
                    if ((p.getWeaponType() == WEAPON_MACHINEGUN || p.getWeaponType() == WEAPON_SMG)) {
                        double continueFiringChance = 0.8;
                        if (distanceToTarget <= optimalRange) {
                            continueFiringChance = 0.92;
                        }
                        if (random.nextDouble() < continueFiringChance) {
                            p.state = "firing";
                        }
                    }
                }
            }

            p.dx *= AI_SPEED_FACTOR;
            p.dz *= AI_SPEED_FACTOR;
        } else {
            // --- No visible target: AI should wander/patrol ---
            if (p.state.equals("idle") || random.nextDouble() < 0.25) {
                // Pick a random direction and move for a while
                double angle = random.nextDouble() * 2 * Math.PI;
                double speed = 0.3 + random.nextDouble() * 0.3;
                p.dx = Math.cos(angle) * speed * AI_SPEED_FACTOR;
                p.dz = Math.sin(angle) * speed * AI_SPEED_FACTOR;
            } else {
                // Continue previous movement
                p.dx *= 0.95;
                p.dz *= 0.95;
            }
        }

        updatePlayer(p);

        // --- Unstuck logic  ---
        double movementDelta = Math.sqrt((p.x - p.prevX) * (p.x - p.prevX) + (p.z - p.prevZ) * (p.z - p.prevZ));
        p.isStuck = movementDelta < STUCK_THRESHOLD && (p.dx != 0 || p.dz != 0);
        if (p.isStuck) {
            double[] testAngles = {0, 45, 90, 135, 180, 225, 270, 315};
            boolean foundEscape = false;
            double bestDistance = 0;
            double bestDx = 0;
            double bestDz = 0;
            for (double angle : testAngles) {
                double testDx = Math.cos(Math.toRadians(angle)) * 0.5;
                double testDz = Math.sin(Math.toRadians(angle)) * 0.5;
                for (double dist = 0.1; dist <= 1.0; dist += 0.1) {
                    double testX = p.x + testDx * dist;
                    double testZ = p.z + testDz * dist;
                    if (isValidMove(testX, testZ, p)) {
                        double clearance = 0;
                        for (double checkDist = 0.1; checkDist <= 1.0; checkDist += 0.1) {
                            double checkX = p.x + testDx * checkDist;
                            double checkZ = p.z + testDz * checkDist;
                            if (isValidMove(checkX, checkZ, p)) clearance += 1.0;
                        }
                        if (clearance > bestDistance) {
                            bestDistance = clearance;
                            bestDx = testDx;
                            bestDz = testDz;
                            foundEscape = true;
                        }
                    }
                }
            }
            if (foundEscape) {
                p.dx = bestDx * 0.8;
                p.dz = bestDz * 0.8;
            } else {
                int currentCellX = (int)p.x;
                int currentCellZ = (int)p.z;
                int searchRadius = 2;
                double nearestOpenX = p.x;
                double nearestOpenZ = p.z;
                double minDist = Double.MAX_VALUE;
                for (int dx = -searchRadius; dx <= searchRadius; dx++) {
                    for (int dz = -searchRadius; dz <= searchRadius; dz++) {
                        int checkX = currentCellX + dx;
                        int checkZ = currentCellZ + dz;
                        if (checkX >= 0 && checkX < MAP_WIDTH && checkZ >= 0 && checkZ < MAP_HEIGHT && grid[checkX][checkZ] == 0) {
                            double centerX = checkX + 0.5;
                            double centerZ = checkZ + 0.5;
                            double dist = Math.sqrt(Math.pow(centerX - p.x, 2) + Math.pow(centerZ - p.z, 2));
                            if (dist < minDist && isValidMove(centerX, centerZ, p)) {
                                minDist = dist;
                                nearestOpenX = centerX;
                                nearestOpenZ = centerZ;
                            }
                        }
                    }
                }
                double escapeX = nearestOpenX - p.x;
                double escapeZ = nearestOpenZ - p.z;
                double mag = Math.sqrt(escapeX * escapeX + escapeZ * escapeZ);
                if (mag > 0) {
                    p.dx = escapeX / mag * 0.7;
                    p.dz = escapeZ / mag * 0.7;
                }
            }
        }
    }

    private boolean isValidMove(double x, double z, Player currentPlayer) {
        int mapX = (int) x;
        int mapZ = (int) z;

        // Check basic bounds and wall collision
        if (mapX < 0 || mapX >= MAP_WIDTH || mapZ < 0 || mapZ >= MAP_HEIGHT || grid[mapX][mapZ] == 1) {
            return false;
        }

        // Check diagonal wall squeeze (only if currentPlayer is not null)
        if (currentPlayer != null) {
            int currentMapX = (int)currentPlayer.x;
            int currentMapZ = (int)currentPlayer.z;

            if (currentMapX != mapX && currentMapZ != mapZ) {
                // Moving diagonally, check both adjacent cells
                if (grid[currentMapX][mapZ] == 1 && grid[mapX][currentMapZ] == 1) {
                    return false; // Can't squeeze through diagonal gap
                }
            }
        }

        // Check collision with other players
        for (Player p : players) {
            if (p == currentPlayer) continue;
            double dist = Math.sqrt((x - p.x) * (x - p.x) + (z - p.z) * (z - p.z));
            if (dist < 0.4) {
                return false;
            }
        }

        return true;
    }



    public void setPlayerInvisible(boolean invisible) {
        this.isPlayerInvisible = invisible;
    }

    public void setPlayerInvincible(boolean invincible) {
        this.isPlayerInvincible = invincible;
    }


    // Replace or add this isVisible method for Player-Player visibility
    private boolean isVisible(Player p1, Player p2) {
        if (!p1.isAI && p2.isAI) {
        } else if (p1.isAI && p2 == humanPlayer && isPlayerInvisible) {
            return false;
        }
        double dx = p2.x - p1.x;
        double dz = p2.z - p1.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > MAX_RENDER_DISTANCE) {
            return false;
        }

        // Use a simpler ray casting approach to avoid issues near walls
        double stepSize = 0.2; // Smaller step size for more accuracy
        int steps = (int) Math.ceil(distance / stepSize);

        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double checkX = p1.x + dx * t;
            double checkZ = p1.z + dz * t;

            int mapX = (int) Math.floor(checkX);
            int mapZ = (int) Math.floor(checkZ);

            if (mapX >= 0 && mapX < MAP_WIDTH && mapZ >= 0 && mapZ < MAP_HEIGHT && grid[mapX][mapZ] == 1) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if a point is visible from a player's position
     * @param p The player
     * @param targetX Target X coordinate
     * @param targetZ Target Z coordinate
     * @return true if the point is visible, false otherwise
     */
    private boolean isVisible(Player p, double targetX, double targetZ) {
        double dx = targetX - p.x;
        double dz = targetZ - p.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > MAX_RENDER_DISTANCE) {
            return false;
        }

        // Use a simpler ray casting approach to avoid issues near walls
        double stepSize = 0.2; // Smaller step size for more accuracy
        int steps = (int) Math.ceil(distance / stepSize);

        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double checkX = p.x + dx * t;
            double checkZ = p.z + dz * t;

            int mapX = (int) Math.floor(checkX);
            int mapZ = (int) Math.floor(checkZ);

            if (mapX >= 0 && mapX < MAP_WIDTH && mapZ >= 0 && mapZ < MAP_HEIGHT && grid[mapX][mapZ] == 1) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if a point is visible from the Tyrant's position
     * @param tyrant The Tyrant
     * @param targetX Target X coordinate
     * @param targetZ Target Z coordinate
     * @return true if the point is visible, false otherwise
     */
    private boolean isVisible(Tyrant tyrant, double targetX, double targetZ) {
        double dx = targetX - tyrant.x;
        double dz = targetZ - tyrant.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > MAX_RENDER_DISTANCE) {
            return false;
        }

        // Use a simpler ray casting approach to avoid issues near walls
        double stepSize = 0.2; // Smaller step size for more accuracy
        int steps = (int) Math.ceil(distance / stepSize);

        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double checkX = tyrant.x + dx * t;
            double checkZ = tyrant.z + dz * t;

            int mapX = (int) Math.floor(checkX);
            int mapZ = (int) Math.floor(checkZ);

            if (mapX >= 0 && mapX < MAP_WIDTH && mapZ >= 0 && mapZ < MAP_HEIGHT && grid[mapX][mapZ] == 1) {
                return false;
            }
        }
        return true;
    }

    // Keep this isVisible method for Player-Pickup visibility
    private boolean isVisible(Player p1, Pickup pickup) {
        double dx = pickup.x - p1.x;
        double dz = pickup.z - p1.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > MAX_RENDER_DISTANCE) {
            return false;
        }

        // Use a simpler ray casting approach to avoid issues near walls
        double stepSize = 0.2; // Smaller step size for more accuracy
        int steps = (int) Math.ceil(distance / stepSize);

        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double checkX = p1.x + dx * t;
            double checkZ = p1.z + dz * t;

            int mapX = (int) Math.floor(checkX);
            int mapZ = (int) Math.floor(checkZ);

            if (mapX >= 0 && mapX < MAP_WIDTH && mapZ >= 0 && mapZ < MAP_HEIGHT && grid[mapX][mapZ] == 1) {
                return false;
            }
        }
        return true;
    }



    /**
     * Plays weapon firing effects and sounds for a player
     */
    private void playWeaponFireEffects(Player shooter) {
        if (shooter == humanPlayer) {
            switch (shooter.getWeaponType()) {
                case WEAPON_SMG:
                    soundManager.playSmgSound();
                    shooter.cooldown = 0.3;
                    shooter.smgMachinegunAmmo -= 1;
                    if (shooter.smgMachinegunAmmo <= 0) shooter.setWeaponType(WEAPON_PISTOL);
                    shooter.stateTimer = 0.3;
                    break;
                case WEAPON_SHOTGUN:
                    soundManager.playDbShotgunSound();
                    shooter.cooldown = 0.8;
                    shooter.shotgunAmmo -= 2;
                    if (shooter.shotgunAmmo < 2) shooter.setWeaponType(WEAPON_PISTOL);
                    shooter.stateTimer = 0.4;
                    break;
                case WEAPON_MACHINEGUN:
                    soundManager.playMachinegunSound();
                    shooter.cooldown = 0.1;
                    shooter.smgMachinegunAmmo -= 1;
                    if (shooter.smgMachinegunAmmo <= 0) shooter.setWeaponType(WEAPON_PISTOL);
                    shooter.stateTimer = 0.1;
                    break;
                default:
                    soundManager.playPistolSound();
                    shooter.cooldown = 0.5;
                    shooter.stateTimer = 0.5;
                    break;
            }
        } else if (shooter.isAI) {
            // AI uses weapon-specific sounds with distance scaling
            switch (shooter.getWeaponType()) {
                case WEAPON_SMG:
                    soundManager.playSoundWithDistance(soundManager.smgSoundId, humanPlayer.x, humanPlayer.z, shooter.x, shooter.z);
                    shooter.cooldown = 0.3;
                    shooter.stateTimer = 0.3;
                    break;
                case WEAPON_SHOTGUN:
                    soundManager.playSoundWithDistance(soundManager.dbShotgunSoundId, humanPlayer.x, humanPlayer.z, shooter.x, shooter.z);
                    shooter.cooldown = 0.8;
                    shooter.stateTimer = 0.4;
                    break;
                case WEAPON_MACHINEGUN:
                    soundManager.playSoundWithDistance(soundManager.machinegunSoundId, humanPlayer.x, humanPlayer.z, shooter.x, shooter.z);
                    shooter.cooldown = 0.1;
                    shooter.stateTimer = 0.1;
                    break;
                default: // Pistol
                    soundManager.playSoundWithDistance(soundManager.pistolSoundId, humanPlayer.x, humanPlayer.z, shooter.x, shooter.z);
                    shooter.cooldown = 0.5;
                    shooter.stateTimer = 0.5;
                    break;
            }
        }
        shooter.state = "firing";
        shooter.animationTimer = shooter.cooldown;
    }

    private void fireWeapon(Player shooter, Player target) {
        // Check if we should fire at the Tyrant instead
        if (tyrantSpawned && tyrant != null && !tyrant.state.equals("death")) {
            // Check if Tyrant is visible to the shooter
            double dx = tyrant.x - shooter.x;
            double dz = tyrant.z - shooter.z;
            double distance = Math.sqrt(dx * dx + dz * dz);

            // If Tyrant is closer than the current target or there is no target, target the Tyrant
            if (target == null || distance < Math.sqrt((target.x - shooter.x) * (target.x - shooter.x) +
                                                     (target.z - shooter.z) * (target.z - shooter.z))) {
                if (isVisible(shooter, tyrant.x, tyrant.z)) {
                    // Check if within weapon range
                    double weaponRange = getWeaponRange(shooter.getWeaponType());
                    if (distance <= weaponRange) {
                        // Fire at Tyrant
                        playWeaponFireEffects(shooter);

                        int damage = getWeaponDamage(shooter.getWeaponType(), distance);
                        if (damage > 0) {
                            applyDamageToTyrant(damage, shooter);
                        }
                    }
                    return;
                }
            }
        }

        if (target != null) {
            if (target.state.equals("death")) {
                return;
            }

            double dx = target.x - shooter.x;
            double dz = target.z - shooter.z;
            double distance = Math.sqrt(dx * dx + dz * dz);

            // Check if target is within weapon's range
            double weaponRange = getWeaponRange(shooter.getWeaponType());
            if (distance > weaponRange) {
                return; // Target is out of range
            }

            // During boss phase, no damage is dealt between players
            if (isBossPhaseActive) {
                // Still play firing animation and sounds, but don't apply damage
                playWeaponFireEffects(shooter);
                return;
            }

            if (target == humanPlayer && isPlayerInvincible) {
                return;
            }

            int baseDamage = getWeaponDamage(shooter.getWeaponType(), distance);
            if (baseDamage > 0) {
                // Calculate damage reduction from armor
                double reduction = target.damageReduction;
                if (target.armor <= 0) {
                    reduction = 0.0;
                    target.damageReduction = 0.0;
                }

                // Apply damage reduction to base damage
                double damage = baseDamage * (1.0 - reduction);

                // Handle armor damage first
                double armorDamage = Math.min(damage, target.armor);
                target.armor -= armorDamage;
                damage -= armorDamage;

                // Update AI damage reduction after armor change
                if (target.isAI) {
                    updateAIDamageReduction(target);
                }

                // Apply remaining damage to health
                if (damage > 0) {
                    target.health -= damage;
                    if (target == humanPlayer) {
                        soundManager.playPlayerHurtSound();
                    }
                }

                // Handle death state
                if (target.health <= 0) {
                    target.health = 0;
                    target.state = "death";
                    target.stateTimer = DEATH_FADE_DURATION;
                    target.despawnTimer = 0; // Reset despawn timer when player enters death state

                    // Track the kill
                    if (shooter != target) { // Don't count self-kills
                        Integer currentKills = playerKills.get(shooter);
                        playerKills.put(shooter, currentKills == null ? 1 : currentKills + 1);
                        Log.d("GameView", (shooter == humanPlayer ? "Player" : "AI") +
                            " killed " + (target == humanPlayer ? "Player" : "AI") +
                            ". New kill count: " + playerKills.get(shooter));
                    }
                    // Track the death
                    Integer currentDeaths = playerDeaths.get(target);
                    playerDeaths.put(target, currentDeaths == null ? 1 : currentDeaths + 1);

                    if (target == humanPlayer) {
                        deathFadeTimer = DEATH_FADE_DURATION;
                        soundManager.playPlayerDeathSound();
                    } else if (target.isAI) {
                        soundManager.playAiPlayerDeathSound(humanPlayer.x, humanPlayer.z, target.x, target.z);
                    }

                    // Heal shooter on kill (AI only)
                    if (shooter.isAI) {
                        shooter.health = Math.min(100, shooter.health + 50);

                        // If AI has between 60-100 armor, allow overhealing up to 200
                        if (shooter.armor >= 60 && shooter.armor <= 100) {
                            shooter.armor = Math.min(200, shooter.armor + 50);
                        } else {
                            // Otherwise just heal up to 100
                            shooter.armor = Math.min(100, shooter.armor + 50);
                        }

                        // Update damage reduction based on new armor value
                        updateAIDamageReduction(shooter);
                    }
                } else {
                    // Handle pain state with armor-based reduction
                    double painChance = getWeaponPainChance(shooter.getWeaponType(), distance);
                    if (random.nextDouble() < painChance) {
                        target.state = "pain";
                        // Pain duration is reduced by armor's damage reduction
                        double reducedDuration = PAIN_DURATION * (1.0 - target.damageReduction);
                        target.stateTimer = reducedDuration;

                        // Apply stun flash effect if it's the player
                        if (target == humanPlayer) {
                            stunFlashTimer = reducedDuration;
                            soundManager.playPlayerPainSound();
                        } else if (target.isAI) {
                            soundManager.playAiPlayerPainSound(humanPlayer.x, humanPlayer.z, target.x, target.z);
                        }
                    }
                }
            }
            // Handle weapon firing effects and sounds
            playWeaponFireEffects(shooter);

            // Apply visual effects based on who was hit
            if (target == humanPlayer) {
                damageFlashTimer = DAMAGE_FLASH_DURATION;
            }
        }
    }
    private int getWeaponDamage(int weaponType, double distance) {
        switch (weaponType) {
            case WEAPON_SMG:
                return distance <= 20.0 ? 18 : 0; // Buffed from 15 to 18 damage
            case WEAPON_SHOTGUN:
                if (distance <= 10.0) return 50; // Updated damage to 50
                else if (distance <= 20.0) return 30; // Updated damage to 30
                return 0;
            case WEAPON_MACHINEGUN:
                return distance <= 40.0 ? 12 : 0; // Buffed from 10 to 12 damage
            default: // Pistol
                return distance <= 20.0 ? 10 : 0; // No change
        }
    }

    private double getWeaponPainChance(int weaponType, double distance) {
        switch (weaponType) {
            case WEAPON_SMG:
                return 0.15; // 15% chance
            case WEAPON_SHOTGUN:
                if (distance <= 10.0) return 0.40; // 40% chance at close range
                else if (distance <= 20.0) return 0.20; // 20% chance at medium range
                return 0.0;
            case WEAPON_MACHINEGUN:
                return 0.10; // 10% chance
            default: // Pistol
                return 0.40; // Nerfed from 50% to 40% chance
        }
    }

    private double getWeaponFiringDuration(int weaponType) {
        switch (weaponType) {
            case WEAPON_SMG:
                return 0.3; // No change
            case WEAPON_SHOTGUN:
                return 0.4; // No change (firing duration remains separate from cooldown)
            case WEAPON_MACHINEGUN:
                return 0.1; // No change
            default: // Pistol
                return 0.5; // No change
        }
    }

    private double getWeaponCooldown(int weaponType) {
        switch (weaponType) {
            case WEAPON_SMG:
                return 0.3; // No change
            case WEAPON_SHOTGUN:
                return 0.8; // No change
            case WEAPON_MACHINEGUN:
                return 0.1; // No change
            default: // Pistol
                return 0.5; // No change
        }
    }

    private double getWeaponRange(int weaponType) {
        switch (weaponType) {
            case WEAPON_SMG:
                return 20.0;
            case WEAPON_SHOTGUN:
                return 20.0;
            case WEAPON_MACHINEGUN:
                return 40.0;
            default: // Pistol
                return 20.0;
        }
    }


    private void respawnPlayer(Player p) {
        p.state = "respawn_cooldown";
        p.stateTimer = 5.0; // Changed from 3.0 to 5.0 seconds

        double[][] spawns;
        if (p.isAI) {
            spawns = new double[][]{{5.5, 5.5}, {40.5, 5.5}, {5.5, 40.5}, {40.5, 40.5}, {20.5, 20.5}, {30.5, 10.5}, {10.5, 30.5}};
        } else {
            spawns = new double[][]{{1.5, 1.5}, {1.5, 48.5}, {48.5, 1.5}, {48.5, 48.5}};
        }

        boolean spawned = false;
        if (!p.isAI) {
            // Human player: pick the spawn farthest from all AI
            double bestDist = -1;
            double[] bestSpawn = spawns[0];
            for (double[] spawn : spawns) {
                int mapX = (int) spawn[0];
                int mapZ = (int) spawn[1];
                if (!isSafeSpawn(mapX, mapZ)) continue;
                double minDist = Double.MAX_VALUE;
                for (Player other : players) {
                    if (other != p && other.isAI) {
                        double dist = Math.sqrt((spawn[0] - other.x) * (spawn[0] - other.x) + (spawn[1] - other.z) * (spawn[1] - other.z));
                        if (dist < minDist) minDist = dist;
                    }
                }
                if (minDist > bestDist) {
                    bestDist = minDist;
                    bestSpawn = spawn;
                }
            }
            p.x = bestSpawn[0];
            p.z = bestSpawn[1];
            spawned = true;
        }

        if (!spawned) {
        for (int attempt = 0; attempt < 50 && !spawned; attempt++) {
            int idx = random.nextInt(spawns.length);
            double spawnX = spawns[idx][0];
            double spawnZ = spawns[idx][1];
            int mapX = (int) spawnX;
            int mapZ = (int) spawnZ;
            if (isSafeSpawn(mapX, mapZ)) {
                boolean tooClose = false;
                for (Player other : players) {
                    if (other == p) continue;
                    double dist = Math.sqrt((spawnX - other.x) * (spawnX - other.x) + (spawnZ - other.z) * (spawnZ - other.z));
                    if (dist < 2.0) {
                        tooClose = true;
                        break;
                    }
                }
                if (!tooClose) {
                    p.x = spawnX;
                    p.z = spawnZ;
                    spawned = true;
                    }
                }
            }
        }

        if (!spawned) {
            for (int attempt = 0; attempt < 100 && !spawned; attempt++) {
                int mapX = random.nextInt(MAP_WIDTH - 2) + 1;
                int mapZ = random.nextInt(MAP_HEIGHT - 2) + 1;
                if (isSafeSpawn(mapX, mapZ)) {
                    boolean tooClose = false;
                    for (Player other : players) {
                        if (other == p) continue;
                        double dist = Math.sqrt((mapX + 0.5 - other.x) * (mapX + 0.5 - other.x) + (mapZ + 0.5 - other.z) * (mapZ + 0.5 - other.z));
                        if (dist < 2.0) {
                            tooClose = true;
                            break;
                        }
                    }
                    if (!tooClose) {
                        p.x = mapX + 0.5;
                        p.z = mapZ + 0.5;
                        spawned = true;
                    }
                }
            }
        }

        if (!spawned) {
            p.x = p.isAI ? 5.5 : 1.5;
            p.z = p.isAI ? 5.5 : 1.5;
        }

        // During boss phase, all players get overhealed
        if (isBossPhaseActive) {
            p.health = 200;
            p.armor = 200;
            p.damageReduction = 0.50;
        } else {
            p.health = 100;
            if (p.isAI) {
                // AI respawns with full armor and scaled damage reduction
                p.armor = 100;
                updateAIDamageReduction(p);
            } else {
                // Human player respawns with buffed large armor
                p.armor = 120;
                p.damageReduction = 0.50;
            }
        }
        p.state = "idle";
        p.stateTimer = 0;
        p.setWeaponType(WEAPON_PISTOL);
        p.smgMachinegunAmmo = 0;
        p.shotgunAmmo = 0;

        // Reset sound states after respawn
        if (p == humanPlayer) {
            soundManager.resetPlayerSoundStates(true);
        }
    }

    private void renderHUD(Canvas canvas) {
        float hudMargin = 10f * density;
        float barWidth = 150f * density;
        float barHeight = 20f * density;
        float barSpacing = 5f * density;

        float healthX = hudMargin;
        float healthY = hudMargin;
        Paint healthBgPaint = new Paint();
        healthBgPaint.setColor(Color.DKGRAY);
        Paint healthFillPaint = new Paint();
        healthFillPaint.setColor(Color.RED);
        float healthRatio = Math.max(0, Math.min(1, humanPlayer.health / 100.0f));
        canvas.drawRect(healthX, healthY, healthX + barWidth, healthY + barHeight, healthBgPaint);
        canvas.drawRect(healthX, healthY, healthX + barWidth * healthRatio, healthY + barHeight, healthFillPaint);

        float armorX = hudMargin;
        float armorY = healthY + barHeight + barSpacing;
        Paint armorBgPaint = new Paint();
        armorBgPaint.setColor(Color.DKGRAY);
        Paint armorFillPaint = new Paint();

        // Set armor bar color based on damage reduction
        if (humanPlayer.damageReduction >= 0.50) {
            armorFillPaint.setColor(Color.rgb(0, 0, 255)); // Blue for 50% reduction
        } else if (humanPlayer.damageReduction >= 0.25) {
            armorFillPaint.setColor(Color.rgb(0, 255, 0)); // Green for 25% reduction
        } else {
            armorFillPaint.setColor(Color.rgb(173, 216, 230)); // Light blue for no/small reduction
        }

        // Scale armor bar to show up to 200
        float armorRatio = Math.max(0, Math.min(1, humanPlayer.armor / 200.0f));
        canvas.drawRect(armorX, armorY, armorX + barWidth, armorY + barHeight, armorBgPaint);
        canvas.drawRect(armorX, armorY, armorX + barWidth * armorRatio, armorY + barHeight, armorFillPaint);

        Paint textPaint = new Paint();
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(20f * density);
        canvas.drawText("Ammo: " + humanPlayer.getAmmo(), hudMargin, armorY + barHeight + barSpacing + 20f * density, textPaint);
    }

    private void render() {
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;

        canvas.drawColor(0xFF000000);
        castRays();

        // --- In render() before drawing ceiling, floor, and walls ---
        // Calculate phase progress
        float phaseProgress = 0f;
        long total = Math.max(gameDurationMs, MIN_GAME_DURATION_MS);
        long elapsed = System.currentTimeMillis() - gameStartTime;
        long uncorruptedPhaseMs = (long)(total * 0.4f);
        long corruptedPhaseStart = uncorruptedPhaseMs;
        long corruptedPhaseEnd = total - 150_000; // 2:30 left
        long corruptedPhaseDuration = corruptedPhaseEnd - corruptedPhaseStart;
        if (elapsed < uncorruptedPhaseMs) {
            phaseProgress = 0f;
        } else if (elapsed >= corruptedPhaseEnd) {
            phaseProgress = 1f;
        } else {
            phaseProgress = (float)(elapsed - corruptedPhaseStart) / (float)corruptedPhaseDuration;
            phaseProgress = Math.max(0f, Math.min(1f, phaseProgress));
        }

        // --- Fog color gradient stops ---
        int[] fogStops = {0xFF3b0505, 0xFF5f0505, 0xFF7f3b08, 0xFFa6660b, 0xFFbb9f0c};
        float[] fogStopsPos = {0f, 0.25f, 0.5f, 0.75f, 1f};
        int fogColor = fogStops[0];
        for (int i = 1; i < fogStops.length; i++) {
            if (phaseProgress <= fogStopsPos[i]) {
                float localT = (phaseProgress - fogStopsPos[i-1]) / (fogStopsPos[i] - fogStopsPos[i-1]);
                fogColor = interpolateColor(fogStops[i-1], fogStops[i], localT);
                break;
            }
        }

        // --- Wall color transition ---
        int wallEndColor = 0xFF5f0505;
        // We'll blend the wall color in the wall loop below

        // --- Ceiling color and skybox alpha ---
        int ceilingStartColor = 0xFF404040;
        int ceilingEndColor = 0xFF5f0505;
        float skyboxAlpha = phaseProgress;
        int ceilingColor = interpolateColor(ceilingStartColor, ceilingEndColor, phaseProgress);
        int ceilingAlpha = (int)(255 * (1f - phaseProgress));

        // --- Music transition ---
        if (!mainThemeStarted && timeRemainingMs <= 147000) { // 2:27 left
            mainThemeStarted = true;
            if (soundManager != null) soundManager.playMainTheme();
        }

        // --- Floor color transition ---
        int floorStartColor = 0xFF202020; // Initial floor color
        int floorEndColor = 0xFF4d0500;   // Target floor color #4d0500
        int currentFloorColor = interpolateColor(floorStartColor, floorEndColor, phaseProgress);
        Paint currentFloorPaint = new Paint();
        currentFloorPaint.setColor(currentFloorColor);

        // --- Draw ceiling (with fade) and skybox ---
        if (skyboxBitmap != null && skyboxAlpha > 0f) {
            Paint skyboxPaint = new Paint();
            skyboxPaint.setAlpha((int)(255 * skyboxAlpha));
            float skyboxHeight = screenHeight / 2f;
            float skyboxWidth = screenWidth;
            float offset = (float)(humanPlayer.yaw / 360.0 * skyboxBitmap.getWidth());
            Rect src = new Rect((int)offset, 0, Math.min((int)offset + skyboxBitmap.getWidth(), skyboxBitmap.getWidth()), skyboxBitmap.getHeight());
            RectF dst = new RectF(0, 0, skyboxWidth, skyboxHeight);
            canvas.drawBitmap(skyboxBitmap, src, dst, skyboxPaint);
        }
        Paint ceilingPhasePaint = new Paint();
        ceilingPhasePaint.setColor(ceilingColor);
        ceilingPhasePaint.setAlpha(ceilingAlpha);
        canvas.drawRect(0, 0, screenWidth, screenHeight / 2, ceilingPhasePaint);

        // --- Draw floor with phase color ---
        canvas.drawRect(0, screenHeight / 2, screenWidth, screenHeight, currentFloorPaint);

        // --- Draw walls with phase color ---
        for (int x = 0; x < screenWidth; x++) {
            RaycastColumn col = raycastData[x];
            float startY = col.drawStart;
            float endY = col.drawEnd;
            float distance = (float) col.distance;
            float factor = (float) (distance / MAX_RENDER_DISTANCE);
            int baseColor = 0xFF363636;
            int wallPhaseColor = interpolateColor(baseColor, wallEndColor, phaseProgress);
            int wallFogged = interpolateColor(wallPhaseColor, fogColor, factor * 0.5f);
            wallPaint.setColor(wallFogged);
            canvas.drawRect(x, startY, x + 1, endY, wallPaint);
        }

        renderSprites(canvas);
        renderWeapon(canvas);
        renderHUD(canvas);
        renderUI(canvas);

        if (ENABLE_MINIMAP) {
            float minimapSize = screenWidth * MINIMAP_SIZE_FACTOR;
            float minimapX = screenWidth - minimapSize;
            float minimapY = 0;
            canvas.drawRect(minimapX, minimapY, minimapX + minimapSize, minimapY + minimapSize, minimapPaint);
            float cellSize = minimapSize / MAP_WIDTH;
            for (int x = 0; x < MAP_WIDTH; x++) {
                for (int y = 0; y < MAP_HEIGHT; y++) {
                    if (grid[x][y] == 1) {
                        canvas.drawRect(minimapX + x * cellSize, minimapY + y * cellSize,
                                minimapX + (x + 1) * cellSize, minimapY + (y + 1) * cellSize, minimapPaint);
                    }
                }
            }
            float playerX = (float) (minimapX + humanPlayer.x * cellSize);
            float playerY = (float) (minimapY + humanPlayer.z * cellSize);
            canvas.drawCircle(playerX, playerY, cellSize / 4, playerDotPaint);
            // Create a blue paint for AI during boss phase
            Paint aiBossPhasePaint = new Paint();
            aiBossPhasePaint.setColor(Color.rgb(0, 150, 255)); // Bright blue

            for (Player p : players) {
                if (p.isAI && !p.state.equals("despawned")) {
                    float aiX = (float) (minimapX + p.x * cellSize);
                    float aiY = (float) (minimapY + p.z * cellSize);
                    // Use blue color for AI during boss phase
                    canvas.drawCircle(aiX, aiY, cellSize / 4, isBossPhaseActive ? aiBossPhasePaint : aiDotPaint);
                }
            }

            // Show Tyrant on minimap if spawned
            if (tyrantSpawned && tyrant != null) {
                float tyrantX = (float) (minimapX + tyrant.x * cellSize);
                float tyrantY = (float) (minimapY + tyrant.z * cellSize);
                // Make Tyrant dot slightly larger and use red color
                canvas.drawCircle(tyrantX, tyrantY, cellSize / 3, aiDotPaint);
            }
        }

        // Render visual effects
        renderVisualEffects(canvas);

        // Render pause menu if active
        if (showPauseMenu) {
            renderPauseMenu(canvas);
        }

        holder.unlockCanvasAndPost(canvas);

        // Check if game is over
        if (timeRemainingMs <= 0) {
            // Start endgame music playlist if not already active
            if (soundManager != null && !soundManager.isEndgamePlaylistActive()) {
                soundManager.startEndgamePlaylist();
            }

            // Activate boss phase when timer reaches zero
            if (!isBossPhaseActive) {
                activateBossPhase();
            }

            // Log final scores
            if (!bossPhaseInitialized) {
                Log.d("GameView", "Game Over! Final Scores:");
                for (Map.Entry<Player, Integer> entry : playerKills.entrySet()) {
                    Player player = entry.getKey();
                    int kills = entry.getValue();
                    Log.d("GameView", (player == humanPlayer ? "Player" : "AI") +
                        " kills: " + kills);
                }
            }
        }
    }

    private void renderVisualEffects(Canvas canvas) {
        // Render damage flash (red)
        if (damageFlashTimer > 0) {
            flashPaint.setColor(Color.argb((int)(128 * (damageFlashTimer / DAMAGE_FLASH_DURATION)), 255, 0, 0));
            canvas.drawRect(0, 0, screenWidth, screenHeight, flashPaint);
            damageFlashTimer = Math.max(0, damageFlashTimer - (1.0 / 60.0));
        }

        // Render stun flash (yellow)
        if (stunFlashTimer > 0) {
            flashPaint.setColor(Color.argb((int)(128 * (stunFlashTimer / PAIN_DURATION)), 255, 255, 0));
            canvas.drawRect(0, 0, screenWidth, screenHeight, flashPaint);
            stunFlashTimer = Math.max(0, stunFlashTimer - (1.0 / 60.0));
        }

        // Render death fade (red engulfing screen)
        if (deathFadeTimer > 0) {
            int alpha = (int)(255 * (1.0 - (deathFadeTimer / DEATH_FADE_DURATION)));
            flashPaint.setColor(Color.argb(alpha, 255, 0, 0));
            canvas.drawRect(0, 0, screenWidth, screenHeight, flashPaint);
            deathFadeTimer = Math.max(0, deathFadeTimer - (1.0 / 60.0));
        }
    }

    private int interpolateColor(int startColor, int endColor, float factor) {
        factor = Math.min(Math.max(factor, 0f), 1f);
        int a = (int) ((Color.alpha(endColor) - Color.alpha(startColor)) * factor + Color.alpha(startColor));
        int r = (int) ((Color.red(endColor) - Color.red(startColor)) * factor + Color.red(startColor));
        int g = (int) ((Color.green(endColor) - Color.green(startColor)) * factor + Color.green(startColor));
        int b = (int) ((Color.blue(endColor) - Color.blue(startColor)) * factor + Color.blue(startColor));
        return Color.argb(a, r, g, b);
    }

    private void renderSprites(Canvas canvas) {
        List<Object> renderables = new ArrayList<>(players);
        renderables.addAll(pickups);

        // Add Tyrant to renderables if spawned
        if (tyrantSpawned && tyrant != null) {
            renderables.add(tyrant);
        }

        // Add Tyrant projectiles to renderables
        if (tyrantSpawned && tyrant != null) {
            renderables.addAll(tyrant.projectiles);
        }

        // Add blood particles to renderables
        renderables.addAll(bloodParticles);

        Collections.sort(renderables, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                double d1 = getDistanceToPlayer(o1);
                double d2 = getDistanceToPlayer(o2);
                return Double.compare(d2, d1);
            }

            private double getDistanceToPlayer(Object o) {
                if (o instanceof Player) {
                    Player p = (Player) o;
                    return Math.sqrt((p.x - humanPlayer.x) * (p.x - humanPlayer.x) +
                                    (p.z - humanPlayer.z) * (p.z - humanPlayer.z));
                } else if (o instanceof Pickup) {
                    Pickup p = (Pickup) o;
                    return Math.sqrt((p.x - humanPlayer.x) * (p.x - humanPlayer.x) +
                                    (p.z - humanPlayer.z) * (p.z - humanPlayer.z));
                } else if (o instanceof Tyrant) {
                    Tyrant t = (Tyrant) o;
                    return Math.sqrt((t.x - humanPlayer.x) * (t.x - humanPlayer.x) +
                                    (t.z - humanPlayer.z) * (t.z - humanPlayer.z));
                } else if (o instanceof Projectile) {
                    Projectile p = (Projectile) o;
                    return Math.sqrt((p.x - humanPlayer.x) * (p.x - humanPlayer.x) +
                                    (p.z - humanPlayer.z) * (p.z - humanPlayer.z));
                } else if (o instanceof BloodParticle) {
                    BloodParticle bp = (BloodParticle) o;
                    return Math.sqrt((bp.x - humanPlayer.x) * (bp.x - humanPlayer.x) +
                                    (bp.z - humanPlayer.z) * (bp.z - humanPlayer.z));
                }
                return Double.MAX_VALUE;
            }
        });

        for (Object o : renderables) {
            if (o instanceof Player) {
                Player p = (Player) o;
                if (p == humanPlayer) continue;
                // Skip despawned AI players
                if (p.state.equals("despawned")) continue;
                double dx = p.x - humanPlayer.x;
                double dz = p.z - humanPlayer.z;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > MAX_RENDER_DISTANCE || distance == 0 || !isVisible(humanPlayer, p))
                    continue;

                double angle = Math.toDegrees(Math.atan2(dz, dx)) - humanPlayer.yaw;
                angle = (angle + 360) % 360;
                if (angle > 180) angle -= 360;
                if (Math.abs(angle) > FOV / 2 + 15) continue;

                double screenX = (angle / (FOV / 2.0)) * (screenWidth / 2.0) + (screenWidth / 2.0);
                double adjustedDistance = Math.max(MIN_SCALING_DISTANCE, distance);
                double maxScale = 2.5;
                double minScale = 0.05;
                double baseScale = maxScale / (1 + Math.exp((adjustedDistance - 10.0) / 10.0));
                baseScale = Math.max(minScale, Math.min(maxScale, baseScale));
                int spriteHeight = (int) (96 * baseScale);
                int spriteWidth = (int) (spriteHeight * (55.0 / 96.0));
                if (spriteWidth > screenWidth) {
                    spriteWidth = screenWidth;
                    spriteHeight = (int) (spriteWidth * (96.0 / 55.0));
                }
                if (spriteHeight > screenHeight) {
                    spriteHeight = screenHeight;
                    spriteWidth = (int) (spriteHeight * (55.0 / 96.0));
                }

                boolean enemySeesPlayer = isVisible(p, humanPlayer);
                boolean enemyFacesPlayer = false;
                if (enemySeesPlayer) {
                    double playerAngleFromEnemy = Math.toDegrees(Math.atan2(humanPlayer.z - p.z, humanPlayer.x - p.x));
                    double yawDiff = Math.abs((p.yaw - playerAngleFromEnemy + 360) % 360);
                    if (yawDiff > 180) yawDiff = 360 - yawDiff;
                    enemyFacesPlayer = yawDiff < 30;
                }
                int direction = enemySeesPlayer && enemyFacesPlayer ? 4 : getSpriteDirection(p.yaw - humanPlayer.yaw);
                int frame = 0;
                switch (p.state) {
                    case "walking":
                        if (p.stateTimer <= 0) p.stateTimer = 0.4;
                        frame = (int) (p.stateTimer / 0.1) % 4;
                        break;
                    case "firing":
                        frame = 4;
                        break;
                    case "pain":
                        frame = 5;
                        break;
                    case "death":
                    case "respawn_cooldown":  // Also show death frame during respawn cooldown
                        // Calculate frame based on death animation progress
                        if (p.state.equals("death")) {
                            frame = Math.min((int) ((DEATH_FADE_DURATION - p.stateTimer) / 0.1), 5);
                        } else {
                            frame = 5; // Stay on last death frame during respawn
                        }
                        Bitmap deathFrame = deathSprites[frame];
                        if (deathFrame == null) {
                            Log.e("GameView", "Death sprite frame " + frame + " is null");
                            continue;
                        }
                        canvas.drawBitmap(deathFrame, null,
                                new RectF((float) (screenX - spriteWidth / 2.0), (float) (screenHeight / 2.0 - spriteHeight / 2.0),
                                        (float) (screenX + spriteWidth / 2.0), (float) (screenHeight / 2.0 + spriteHeight / 2.0)), spritePaint);
                        continue;
                    default:
                        frame = 0;
                        break;
                }
                Bitmap enemyFrame = enemySprites[direction][frame];
                if (enemyFrame == null) {
                    Log.e("GameView", "Enemy sprite frame direction=" + direction + ", frame=" + frame + " is null");
                    continue;
                }
                canvas.drawBitmap(enemyFrame, null,
                        new RectF((float) (screenX - spriteWidth / 2.0), (float) (screenHeight / 2.0 - spriteHeight / 2.0),
                                (float) (screenX + spriteWidth / 2.0), (float) (screenHeight / 2.0 + spriteHeight / 2.0)), spritePaint);
            } else if (o instanceof Pickup) {
                Pickup pickup = (Pickup) o;
                double dx = pickup.x - humanPlayer.x;
                double dz = pickup.z - humanPlayer.z;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > 20.0 || distance == 0 || !isVisible(humanPlayer, pickup)) continue;

                double angle = Math.toDegrees(Math.atan2(dz, dx)) - humanPlayer.yaw;
                angle = (angle + 360) % 360;
                if (angle > 180) angle -= 360;
                if (Math.abs(angle) > FOV / 2) continue;

                double screenX = (angle / (FOV / 2.0)) * (screenWidth / 2.0) + (screenWidth / 2.0);
                double baseScale = 5.0 / Math.max(distance, 0.1);
                baseScale = Math.min(2.0, Math.max(0.2, baseScale));

                // Calculate sprite dimensions based on type
                int spriteWidth = 0, spriteHeight = 0;
                String spriteName;
                if (pickup.type.equals("weapon")) {
                    spriteName = pickup.subtype + "_pickup";
                } else {
                    spriteName = pickup.subtype + "_" + pickup.type + "_pickup";
                }

                // Set dimensions based on pickup type
                switch (spriteName) {
                    case "small_health_pickup":
                        spriteWidth = 30;
                        spriteHeight = 32;
                        break;
                    case "medium_health_pickup":
                    case "large_health_pickup":
                        spriteWidth = 47;
                        spriteHeight = 32;
                        break;
                    case "small_armor_pickup":
                        spriteWidth = 34;
                        spriteHeight = 32;
                        break;
                    case "medium_armor_pickup":
                    case "large_armor_pickup":
                        spriteWidth = 58;
                        spriteHeight = 32;
                        break;
                    case "smg_pickup":
                        spriteWidth = 100;
                        spriteHeight = 32;
                        break;
                    case "dbshotgun_pickup":
                        spriteWidth = 123;
                        spriteHeight = 32;
                        break;
                    case "machinegun_pickup":
                        spriteWidth = 108;
                        spriteHeight = 32;
                        break;
                    default:
                        continue;
                }

                spriteWidth = (int)(spriteWidth * baseScale);
                spriteHeight = (int)(spriteHeight * baseScale);

                int alpha = (int)(255 * (1.0 - distance / 20.0));
                spritePaint.setAlpha(alpha);

                int resourceId = getResourceId(spriteName);
                if (resourceId == 0) continue;

                Bitmap pickupSprite = BitmapFactory.decodeResource(getResources(), resourceId);
                if (pickupSprite == null) continue;

                // Fixed positioning - properly aligned with floor
                float spriteBottom = screenHeight / 2.0f + screenHeight / (2.0f * (float)distance);
                float spriteTop = spriteBottom - spriteHeight;

                canvas.drawBitmap(pickupSprite, null,
                        new RectF((float)(screenX - spriteWidth / 2.0), spriteTop,
                                (float)(screenX + spriteWidth / 2.0), spriteBottom), spritePaint);

                spritePaint.setAlpha(255);

                if (distance < 0.5) {
                    collectPickup(humanPlayer, pickup);
                }
            } else if (o instanceof Tyrant) {
                Tyrant t = (Tyrant) o;
                double dx = t.x - humanPlayer.x;
                double dz = t.z - humanPlayer.z;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > MAX_RENDER_DISTANCE || distance == 0 || !isVisible(humanPlayer, t.x, t.z))
                    continue;

                double angle = Math.toDegrees(Math.atan2(dz, dx)) - humanPlayer.yaw;
                angle = (angle + 360) % 360;
                if (angle > 180) angle -= 360;
                if (Math.abs(angle) > FOV / 2 + 15) continue;

                double screenX = (angle / (FOV / 2.0)) * (screenWidth / 2.0) + (screenWidth / 2.0);
                double adjustedDistance = Math.max(MIN_SCALING_DISTANCE, distance);

                // Tyrant is bigger than regular enemies
                double maxScale = 4.0; // Larger scale for Tyrant
                double minScale = 0.1;
                double baseScale = maxScale / (1 + Math.exp((adjustedDistance - 10.0) / 10.0));
                baseScale = Math.max(minScale, Math.min(maxScale, baseScale));
                int spriteHeight = (int) (128 * baseScale); // Taller sprite
                int spriteWidth = (int) (spriteHeight * (65.0 / 128.0));
                if (spriteWidth > screenWidth) {
                    spriteWidth = screenWidth;
                    spriteHeight = (int) (spriteWidth * (128.0 / 65.0));
                }

                // Get the appropriate Tyrant sprite
                Bitmap tyrantFrame;
                try {
                    // Get the appropriate Tyrant sprite directly from the Tyrant class
                    // This ensures consistent sprite selection logic
                    if (t.state.equals("death")) {
                        // Death animation
                        int frame = Math.min((int) ((DEATH_FADE_DURATION - t.stateTimer) / (DEATH_FADE_DURATION / 9)), 8);
                        // Validate frame is within bounds
                        if (frame < 0 || frame >= tyrantDeathSprites.length) {
                            frame = 0;
                        }
                        tyrantFrame = tyrantDeathSprites[frame];
                    } else {
                        tyrantFrame = t.getCurrentFrame(tyrantSprites, tyrantDeathSprites, this);
                    }

                    if (tyrantFrame == null) {
                        Log.e("GameView", "Tyrant sprite frame is null, using fallback");
                        // Use first sprite as fallback
                        tyrantFrame = tyrantSprites[0][0];
                        if (tyrantFrame == null) {
                            Log.e("GameView", "Fallback Tyrant sprite is also null, skipping render");
                            continue;
                        }
                    }
                } catch (Exception e) {
                    Log.e("GameView", "Error rendering Tyrant: " + e.getMessage(), e);
                    continue;
                }

                // Draw the Tyrant sprite
                canvas.drawBitmap(tyrantFrame, null,
                        new RectF((float) (screenX - spriteWidth / 2.0), (float) (screenHeight / 2.0 - spriteHeight / 2.0),
                                (float) (screenX + spriteWidth / 2.0), (float) (screenHeight / 2.0 + spriteHeight / 2.0)), spritePaint);

            } else if (o instanceof BloodParticle) {
                BloodParticle bp = (BloodParticle) o;
                if (!bp.isAlive()) continue;

                double dx = bp.x - humanPlayer.x;
                double dz = bp.z - humanPlayer.z;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > MAX_RENDER_DISTANCE || distance == 0) continue;

                double angle = Math.toDegrees(Math.atan2(dz, dx)) - humanPlayer.yaw;
                angle = (angle + 360) % 360;
                if (angle > 180) angle -= 360;
                if (Math.abs(angle) > FOV / 2 + 15) continue;

                double screenX = (angle / (FOV / 2.0)) * (screenWidth / 2.0) + (screenWidth / 2.0);

                // Calculate Y position based on particle's Y coordinate and distance
                double heightOffset = (bp.y - 0.5) / distance; // Relative to ground level
                float screenY = (float) (screenHeight / 2.0 - heightOffset * screenHeight / 4.0);

                // Scale particle size based on distance
                double baseScale = 10.0 / Math.max(distance, 0.1);
                baseScale = Math.min(2.0, Math.max(0.1, baseScale));
                int particleSize = (int) (bp.size * baseScale);

                // Create blood paint with alpha based on particle life
                Paint bloodPaint = new Paint();
                int alpha = bp.getAlpha();
                bloodPaint.setColor(Color.argb(alpha, 139, 0, 0)); // Dark red blood color
                bloodPaint.setAntiAlias(true);

                // Draw blood particle as a small rectangle (tiny box)
                float halfSize = particleSize / 2.0f;
                canvas.drawRect(
                    (float) screenX - halfSize, screenY - halfSize,
                    (float) screenX + halfSize, screenY + halfSize,
                    bloodPaint
                );

            } else if (o instanceof Projectile) {
                Projectile p = (Projectile) o;
                if (!p.active) continue;

                double dx = p.x - humanPlayer.x;
                double dz = p.z - humanPlayer.z;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > MAX_RENDER_DISTANCE || distance == 0 || !isVisible(humanPlayer, p.x, p.z))
                    continue;

                double angle = Math.toDegrees(Math.atan2(dz, dx)) - humanPlayer.yaw;
                angle = (angle + 360) % 360;
                if (angle > 180) angle -= 360;
                if (Math.abs(angle) > FOV / 2 + 5) continue;

                double screenX = (angle / (FOV / 2.0)) * (screenWidth / 2.0) + (screenWidth / 2.0);
                double baseScale = 5.0 / Math.max(distance, 0.1);
                baseScale = Math.min(1.5, Math.max(0.2, baseScale));

                // Draw projectile as a red circle
                int projectileSize = (int) (20 * baseScale);
                projectilePaint.setColor(p.isSpecialAttack ? Color.YELLOW : Color.RED);

                // Calculate proper Y position based on distance
                float projectileY = screenHeight / 2.0f;

                canvas.drawCircle((float) screenX, projectileY, projectileSize, projectilePaint);
            }
        }
    }


    public void spawnPickups() {
        List<Pickup> tempPickups = new ArrayList<>();
        int pickupCount = 0;
        int maxPickups = 100; // Increased from 100 to allow more items
        for (int x = 1; x < MAP_WIDTH - 1; x++) {
            for (int z = 1; z < MAP_HEIGHT - 1; z++) {
                if (grid[x][z] == 0 && pickupCount < maxPickups) {
                    double distToSpawn1 = Math.sqrt((x - 1.5) * (x - 1.5) + (z - 1.5) * (z - 1.5));
                    double distToSpawn2 = Math.sqrt((x - 1.5) * (x - 1.5) + (z - 48.5) * (z - 48.5));
                    double distToSpawn3 = Math.sqrt((x - 48.5) * (x - 48.5) + (z - 1.5) * (z - 1.5));
                    double distToSpawn4 = Math.sqrt((x - 48.5) * (x - 48.5) + (z - 48.5) * (z - 48.5));
                    if (distToSpawn1 > 5 && distToSpawn2 > 5 && distToSpawn3 > 5 && distToSpawn4 > 5) {
                        int adjacentEmpty = 0;
                        for (int dx = -2; dx <= 2; dx++) { // Expanded range to detect larger open areas
                            for (int dz = -2; dz <= 2; dz++) {
                                if (dx == 0 && dz == 0) continue;
                                int newX = x + dx;
                                int newZ = z + dz;
                                if (newX >= 0 && newX < MAP_WIDTH && newZ >= 0 && newZ < MAP_HEIGHT && grid[newX][newZ] == 0) {
                                    adjacentEmpty++;
                                }
                            }
                        }
                        if (adjacentEmpty >= 15 && random.nextDouble() < 0.3) { // Adjusted threshold and probability for larger open areas
                            String type = "";
                            String subtype = "";
                            int typeRoll = random.nextInt(100);
                            if (typeRoll < 40) { // Health: 40%
                                type = "health";
                                int subRoll = random.nextInt(100);
                                if (subRoll < 70) subtype = "small"; // 70%
                                else if (subRoll < 90) subtype = "medium"; // 20%
                                else subtype = "large"; // 10%
                            } else if (typeRoll < 80) { // Armor: 40%
                                type = "armor";
                                int subRoll = random.nextInt(100);
                                if (subRoll < 70) subtype = "small"; // 70%
                                else if (subRoll < 90) subtype = "medium"; // 20%
                                else subtype = "large"; // 10%
                            } else { // Weapons: 20%
                                type = "weapon";
                                int subRoll = random.nextInt(100);
                                if (subRoll < 33) subtype = "smg";
                                else if (subRoll < 66) subtype = "dbshotgun";
                                else subtype = "machinegun";
                            }
                            tempPickups.add(new Pickup(x + 0.5, z + 0.5, type, subtype));
                            pickupCount++;
                        }
                    }
                }
            }
        }
        // Add guaranteed random weapon near player spawn
        int attempts = 0;
        int maxAttempts = 50;
        while (attempts < maxAttempts && pickupCount < maxPickups) {
            int offsetX = random.nextInt(5) + 1;
            int offsetZ = random.nextInt(5) + 1;
            int x = (int) (1.5 + (random.nextBoolean() ? offsetX : -offsetX));
            int z = (int) (1.5 + (random.nextBoolean() ? offsetZ : -offsetZ));
            if (x >= 1 && x < MAP_WIDTH - 1 && z >= 1 && z < MAP_HEIGHT - 1 && grid[x][z] == 0) {
                double distToPlayer = Math.sqrt((x + 0.5 - 1.5) * (x + 0.5 - 1.5) + (z + 0.5 - 1.5) * (z + 0.5 - 1.5));
                if (distToPlayer >= 5) {
                    String subtype = random.nextInt(3) == 0 ? "smg" : random.nextInt(2) == 0 ? "dbshotgun" : "machinegun";
                    tempPickups.add(new Pickup(x + 0.5, z + 0.5, "weapon", subtype));
                    pickupCount++;
                    break;
                }
            }
            attempts++;
        }
        if (attempts >= maxAttempts) {
            Log.w("GameView", "Failed to spawn initial weapon near player, max attempts reached");
        }
        pickups = tempPickups;
        Log.d("GameView", "Spawned " + pickupCount + " pickups");
    }
    private void collectPickup(Player p, Pickup pickup) {
        if (pickup.type.equals("health")) {
            if (pickup.subtype.equals("small")) {
                // Small health can increase health infinitely
                p.health += 5;
                if (p == humanPlayer) soundManager.playItemUpSound();
            } else if (pickup.subtype.equals("medium")) {
                // Medium health only works up to 100
                if (p.health < 100) {
                p.health = Math.min(100, p.health + 25);
                if (p == humanPlayer) soundManager.playItemUpSound();
                }
            } else if (pickup.subtype.equals("large")) {
                // Large health only works up to 100
                if (p.health < 100) {
                p.health = Math.min(100, p.health + 50);
                if (p == humanPlayer) soundManager.playLargeItemSound();
                }
            }
            Log.d("GameView", (p.isAI ? "AI" : "Player") + " collected " + pickup.subtype + " health, new health: " + p.health);
        } else if (pickup.type.equals("armor")) {
            boolean shouldCollect = false;

            if (pickup.subtype.equals("small")) {
                // Small armor can increase up to 200
                if (p.armor < 200) {
                    p.armor = Math.min(200, p.armor + 5);
                    shouldCollect = true;
                }
            } else if (pickup.subtype.equals("medium")) {
                // Medium armor sets to 50 and gives 25% reduction
                if (p.armor < 50 || p.damageReduction < 0.25) {
                    p.armor = Math.min(p.armor, 50); // Don't reduce armor if it's over 50
            if (p.armor < 50) {
                        p.armor = 50;
                    }
                    if (p.armor > 0) {
                        p.damageReduction = Math.max(p.damageReduction, 0.25);
                    }
                    shouldCollect = true;
                }
            } else if (pickup.subtype.equals("large")) {
                // Large armor sets to 100 and gives 50% reduction
                if (p.armor < 100 || p.damageReduction < 0.50) {
                    p.armor = Math.min(p.armor, 100); // Don't reduce armor if it's over 100
                    if (p.armor < 100) {
                        p.armor = 100;
            }
                    if (p.armor > 0) {
                        p.damageReduction = 0.50;
                    }
                    shouldCollect = true;
                }
            }

            if (shouldCollect) {
            if (p == humanPlayer) {
                    if (pickup.subtype.equals("small")) {
                    soundManager.playItemUpSound();
                    } else if (pickup.subtype.equals("medium") || pickup.subtype.equals("large")) {
                    soundManager.playLargeItemSound();
                }
            }
                Log.d("GameView", (p.isAI ? "AI" : "Player") + " collected " + pickup.subtype +
                    " armor, new armor: " + p.armor + ", damage reduction: " + p.damageReduction);
            }
        } else if (pickup.type.equals("weapon")) {
            if (pickup.subtype.equals("smg") && p.smgMachinegunAmmo < 200) {
                if (p.smgMachinegunAmmo == 0) p.smgMachinegunAmmo = 100;
                else p.smgMachinegunAmmo = Math.min(200, p.smgMachinegunAmmo + 100);
                p.setWeaponType(WEAPON_SMG);
            } else if (pickup.subtype.equals("dbshotgun") && p.shotgunAmmo < 80) {
                if (p.shotgunAmmo == 0) p.shotgunAmmo = 80;
                else p.shotgunAmmo = Math.min(80, p.shotgunAmmo + 40);
                p.setWeaponType(WEAPON_SHOTGUN);
            } else if (pickup.subtype.equals("machinegun") && p.smgMachinegunAmmo < 200) {
                if (p.smgMachinegunAmmo == 0) p.smgMachinegunAmmo = 100;
                else p.smgMachinegunAmmo = Math.min(200, p.smgMachinegunAmmo + 100);
                p.setWeaponType(WEAPON_MACHINEGUN);
            }
            if (p == humanPlayer) soundManager.playGunPickupSound();
            Log.d("GameView", (p.isAI ? "AI" : "Player") + " collected " + pickup.subtype + " weapon, ammo: " + p.getAmmo());
        }

        if (p.armor <= 0) {
            p.damageReduction = 0.0; // Reset damage reduction when armor is depleted
        }

        pickup.respawnTime = System.currentTimeMillis() + 15000;
        pickupQueue.add(new int[]{(int) pickup.x, (int) pickup.z, (int) pickup.respawnTime});
        pickups.remove(pickup);
    }

    private void handleRespawn() {
        long currentTime = System.currentTimeMillis();
        List<int[]> toRemove = new ArrayList<>();
        for (int[] entry : pickupQueue) {
            if (currentTime >= entry[2] && random.nextDouble() < 0.05) {
                int x = entry[0];
                int z = entry[1];
                if (grid[x][z] == 0) {
                    int typeRoll = random.nextInt(100);
                    String type = typeRoll < 30 ? "health" : typeRoll < 60 ? "armor" : "weapon";
                    String subtype = "";
                    int subRoll = random.nextInt(100);
                    if (type.equals("health")) {
                        if (subRoll < 70) subtype = "small"; // 70%
                        else if (subRoll < 90) subtype = "medium"; // 20%
                        else subtype = "large"; // 10%
                    } else if (type.equals("armor")) {
                        if (subRoll < 70) subtype = "small"; // 70%
                        else if (subRoll < 90) subtype = "medium"; // 20%
                        else subtype = "large"; // 10%
                    } else {
                        if (subRoll < 33) subtype = "smg";
                        else if (subRoll < 66) subtype = "dbshotgun";
                        else subtype = "machinegun";
                    }
                    pickups.add(new Pickup(x + 0.5, z + 0.5, type, subtype));
                }
                toRemove.add(entry);
            }
        }
        pickupQueue.removeAll(toRemove);
    }


    private int getSpriteDirection(double yaw) {
        yaw = (yaw + 360) % 360;
        if (yaw >= 337.5 || yaw < 22.5) return 0;
        if (yaw < 67.5) return 1;
        if (yaw < 112.5) return 2;
        if (yaw < 157.5) return 3;
        if (yaw < 202.5) return 4;
        if (yaw < 247.5) return 5;
        if (yaw < 292.5) return 6;
        return 7;
    }


    // Update renderWeapon (replace the existing method)
    private void renderWeapon(Canvas canvas) {
        Bitmap frame = humanPlayer.getCurrentWeaponFrame(pistolSprites, smgSprites, shotgunSprites, machinegunSprites);
        if (frame == null) {
            Log.e("GameView", "Weapon frame is null for weapon type: " + humanPlayer.getWeaponType());
            return;
        }

        // Calculate base scaling factor based on screen width
        float screenScaleFactor = screenWidth / 1920f; // Base resolution reference
        float scaledDensity = density * screenScaleFactor;

        // Define weapon dimensions with proper scaling
        float pistolSizeX = 107 * scaledDensity;
        float pistolSizeY = 132 * scaledDensity;
        float shotgunSizeX = 188 * scaledDensity;
        float shotgunSizeY = 140 * scaledDensity;
        float machinegunSizeX = 239 * scaledDensity;
        float machinegunSizeY = 122 * scaledDensity;
        float smgSizeX = 89 * scaledDensity;
        float smgSizeY = 145 * scaledDensity;

        // Get right joystick position and radius
        float joystickX = lookJoystick.centerX;
        float joystickRadius = lookJoystick.radius;
        float spacing = 10 * scaledDensity; // Space between weapon and joystick

        RectF dest;
        float weaponX, weaponY;

        switch (humanPlayer.getWeaponType()) {
            case WEAPON_SMG:
                // Position SMG to the left of right joystick
                weaponX = joystickX - joystickRadius - smgSizeX - spacing;
                weaponY = screenHeight - smgSizeY;
                dest = new RectF(weaponX, weaponY, weaponX + smgSizeX, screenHeight);
                break;

            case WEAPON_SHOTGUN:
                // Position shotgun to the left of right joystick
                weaponX = joystickX - joystickRadius - shotgunSizeX - spacing;
                weaponY = screenHeight - shotgunSizeY;
                dest = new RectF(weaponX, weaponY, weaponX + shotgunSizeX, screenHeight);
                break;

            case WEAPON_MACHINEGUN:
                // Keep machine gun centered horizontally
                weaponX = (screenWidth - machinegunSizeX) / 2;
                weaponY = screenHeight - machinegunSizeY;
                dest = new RectF(weaponX, weaponY, weaponX + machinegunSizeX, screenHeight);
                break;

            default: // Pistol
                // Position pistol to the left of right joystick
                weaponX = joystickX - joystickRadius - pistolSizeX - spacing;
                weaponY = screenHeight - pistolSizeY;
                dest = new RectF(weaponX, weaponY, weaponX + pistolSizeX, screenHeight);
                break;
        }

        // Add slight weapon bob effect based on movement
        if (humanPlayer.state.equals("walking")) {
            float bobAmount = (float) Math.sin(humanPlayer.animationTimer * 10) * 5 * scaledDensity;
            dest.top += bobAmount;
            dest.bottom += bobAmount;
        }

        canvas.drawBitmap(frame, null, dest, spritePaint);
    }
    private void renderUI(Canvas canvas) {
        Paint uiPaint = new Paint();
        uiPaint.setColor(0x80FFFFFF);
        canvas.drawCircle(movementJoystick.centerX, movementJoystick.centerY, movementJoystick.radius, uiPaint);
        canvas.drawCircle(lookJoystick.centerX, lookJoystick.centerY, lookJoystick.radius, uiPaint);
        canvas.drawRect(shootButton, uiPaint);
        canvas.drawRect(switchButton, uiPaint);

        // Draw pause button
        if (pauseButtonBitmap != null) {
            canvas.drawBitmap(pauseButtonBitmap, null, pauseButtonBounds, spritePaint);
        }

        // Draw timer in the center of the screen
        String timeStr;
        if (isBossPhaseActive) {
            // Show "BOSS PHASE" instead of timer when boss phase is active
            timeStr = "FINAL TRIAL";
            timerPaint.setColor(Color.RED);
        } else {
            timeStr = String.format("%02d:%02d", timeRemainingMs / 60000, (timeRemainingMs / 1000) % 60);
            timerPaint.setColor(Color.WHITE);
        }
        timerPaint.setTextAlign(Paint.Align.CENTER); // Center align for middle positioning
        canvas.drawText(timeStr,
            screenWidth / 2f, // Center horizontally
            pauseButtonBounds.centerY() + timerPaint.getTextSize() / 3, // Same vertical alignment as before
            timerPaint);
    }


    private void castRays() {
        for (int x = 0; x < screenWidth; x++) {
            double cameraX = 2 * x / (double) screenWidth - 1;
            double rayAngle = humanPlayer.yaw + (cameraX * FOV / 2.0);
            double rayDirX = Math.cos(Math.toRadians(rayAngle));
            double rayDirY = Math.sin(Math.toRadians(rayAngle));
            int mapX = (int) humanPlayer.x;
            int mapY = (int) humanPlayer.z;
            double sideDistX, sideDistY;
            double deltaDistX = Math.abs(1 / rayDirX);
            double deltaDistY = Math.abs(1 / rayDirY);
            int stepX, stepY;
            if (rayDirX < 0) {
                stepX = -1;
                sideDistX = (humanPlayer.x - mapX) * deltaDistX;
            } else {
                stepX = 1;
                sideDistX = (mapX + 1.0 - humanPlayer.x) * deltaDistX;
            }
            if (rayDirY < 0) {
                stepY = -1;
                sideDistY = (humanPlayer.z - mapY) * deltaDistY;
            } else {
                stepY = 1;
                sideDistY = (mapY + 1.0 - humanPlayer.z) * deltaDistY;
            }
            int hit = 0;
            int side = 0;
            while (hit == 0) {
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX;
                    mapX += stepX;
                    side = 0;
                } else {
                    sideDistY += deltaDistY;
                    mapY += stepY;
                    side = 1;
                }
                if (mapX >= 0 && mapX < MAP_WIDTH && mapY >= 0 && mapY < MAP_HEIGHT) {
                    if (grid[mapX][mapY] == 1) hit = 1;
                } else {
                    hit = 1;
                }
            }
            double distance;
            if (side == 0) {
                distance = (mapX - humanPlayer.x + (1.0 - stepX) / 2.0) / rayDirX;
            } else {
                distance = (mapY - humanPlayer.z + (1.0 - stepY) / 2.0) / rayDirY;
            }
            if (distance > MAX_RENDER_DISTANCE) distance = MAX_RENDER_DISTANCE;
            int lineHeight = (int) (screenHeight / (distance * 0.8));
            int drawStart = -lineHeight / 2 + screenHeight / 2;
            if (drawStart < 0) drawStart = 0;
            int drawEnd = lineHeight / 2 + screenHeight / 2;
            if (drawEnd >= screenHeight) drawEnd = screenHeight - 1;
            double wallX = side == 0 ? humanPlayer.z + distance * rayDirY : humanPlayer.x + distance * rayDirX;
            wallX -= Math.floor(wallX);
            raycastData[x] = new RaycastColumn(distance, drawStart, drawEnd, wallX, side);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void verifySpriteDimensions(Resources res, String[] spriteNames, int expectedWidth, int expectedHeight) {
        for (String name : spriteNames) {
            int resId;
            switch (name) {
                case "pistol_0":
                    resId = R.drawable.pistol_0;
                    break;
                case "pistol_1":
                    resId = R.drawable.pistol_1;
                    break;
                case "pistol_2":
                    resId = R.drawable.pistol_2;
                    break;
                case "pistol_3":
                    resId = R.drawable.pistol_3;
                    break;
                case "pistol_4":
                    resId = R.drawable.pistol_4;
                    break;
                default:
                    continue;
            }
            Bitmap bitmap = BitmapFactory.decodeResource(res, resId);
            if (bitmap.getWidth() != expectedWidth || bitmap.getHeight() != expectedHeight) {
                Log.e("SpriteCheck", "Sprite " + name + " has incorrect dimensions: " +
                        bitmap.getWidth() + "x" + bitmap.getHeight() + ", expected " +
                        expectedWidth + "x" + expectedHeight);
            }
        }
    }

    private void verifyEnemySpriteDimensions(Resources res, String[] spriteNames, int[][] expectedDims, int frameIndex, int expectedDeathWidth, int expectedDeathHeight) {
        for (int i = 0; i < spriteNames.length; i++) {
            int resId = getResourceId(spriteNames[i]);
            if (resId == 0) {
                continue;
            }
            Bitmap bitmap = BitmapFactory.decodeResource(res, resId);
            if (spriteNames[i].startsWith("player_death_")) {
                if (bitmap.getWidth() != expectedDeathWidth || bitmap.getHeight() != expectedDeathHeight) {
                    Log.e("SpriteCheck", "Sprite " + spriteNames[i] + " has incorrect dimensions: " +
                            bitmap.getWidth() + "x" + bitmap.getHeight() + ", expected " +
                            expectedDeathWidth + "x" + expectedDeathHeight);
                }
            } else {
                int direction = i / (spriteNames.length / 8);
                if (bitmap.getWidth() != expectedDims[direction][0] || bitmap.getHeight() != expectedDims[direction][1]) {
                    Log.e("SpriteCheck", "Sprite " + spriteNames[i] + " has incorrect dimensions: " +
                            bitmap.getWidth() + "x" + bitmap.getHeight() + ", expected " +
                            expectedDims[direction][0] + "x" + expectedDims[direction][1]);
                }
            }
        }
    }


    private int getResourceId(String name) {
        switch (name) {
            case "north0":
                return R.drawable.north0;
            case "north1":
                return R.drawable.north1;
            case "north2":
                return R.drawable.north2;
            case "north3":
                return R.drawable.north3;
            case "northfire":
                return R.drawable.northfire;
            case "painnorth":
                return R.drawable.painnorth;
            case "northeast0":
                return R.drawable.northeast0;
            case "northeast1":
                return R.drawable.northeast1;
            case "northeast2":
                return R.drawable.northeast2;
            case "northeast3":
                return R.drawable.northeast3;
            case "northeastfire":
                return R.drawable.northeastfire;
            case "painnortheast":
                return R.drawable.painnortheast;
            case "east0":
                return R.drawable.east0;
            case "east1":
                return R.drawable.east1;
            case "east2":
                return R.drawable.east2;
            case "east3":
                return R.drawable.east3;
            case "eastfire":
                return R.drawable.eastfire;
            case "paineast":
                return R.drawable.paineast;
            case "southeast0":
                return R.drawable.southeast0;
            case "southeast1":
                return R.drawable.southeast1;
            case "southeast2":
                return R.drawable.southeast2;
            case "southeast3":
                return R.drawable.southeast3;
            case "southeastfire":
                return R.drawable.southeastfire;
            case "painsoutheast":
                return R.drawable.painsoutheast;
            case "south0":
                return R.drawable.south0;
            case "south1":
                return R.drawable.south1;
            case "south2":
                return R.drawable.south2;
            case "south3":
                return R.drawable.south3;
            case "southfire":
                return R.drawable.southfire;
            case "painsouth":
                return R.drawable.painsouth;
            case "southwest0":
                return R.drawable.southwest0;
            case "southwest1":
                return R.drawable.southwest1;
            case "southwest2":
                return R.drawable.southwest2;
            case "southwest3":
                return R.drawable.southwest3;
            case "southwestfire":
                return R.drawable.southwestfire;
            case "painsouthwest":
                return R.drawable.painsouthwest;
            case "west0":
                return R.drawable.west0;
            case "west1":
                return R.drawable.west1;
            case "west2":
                return R.drawable.west2;
            case "west3":
                return R.drawable.west3;
            case "westfire":
                return R.drawable.westfire;
            case "painwest":
                return R.drawable.painwest;
            case "northwest0":
                return R.drawable.northwest0;
            case "northwest1":
                return R.drawable.northwest1;
            case "northwest2":
                return R.drawable.northwest2;
            case "northwest3":
                return R.drawable.northwest3;
            case "northwestfire":
                return R.drawable.northwestfire;
            case "painnorthwest":
                return R.drawable.painnorthwest;
            case "small_health_pickup":
                return R.drawable.small_health_pickup;
            case "medium_health_pickup":
                return R.drawable.medium_health_pickup;
            case "large_health_pickup":
                return R.drawable.large_health_pickup;
            case "small_armor_pickup":
                return R.drawable.small_armor_pickup;
            case "medium_armor_pickup":
                return R.drawable.medium_armor_pickup;
            case "large_armor_pickup":
                return R.drawable.large_armor_pickup;
            case "smg_pickup":
                return R.drawable.smg_pickup;
            case "dbshotgun_pickup":
                return R.drawable.dbshotgun_weapon_pickup;
            case "machinegun_pickup":
                return R.drawable.machinegun_weapon_pickup;
            default:
                return 0;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int pointerIndex = event.getActionIndex();
        int pointerId = event.getPointerId(pointerIndex);
        float x = event.getX(pointerIndex);
        float y = event.getY(pointerIndex);

        // Handle pause menu first
        if (showPauseMenu) {
            // Leaderboard scroll area
            float leaderboardWidth = Math.max(0.45f * screenWidth, 260 * density);
            float leaderboardLeft = screenWidth - leaderboardWidth - 0.03f * screenWidth;
            float leaderboardTop = 0.06f * screenHeight;
            float rowHeight = Math.max(0.045f * screenHeight, 24 * density);
            float headerHeight = rowHeight * 1.2f;
            float visibleRows = (screenHeight - leaderboardTop - 24 * density - headerHeight) / rowHeight;
            float visibleHeight = headerHeight + rowHeight * visibleRows + 24 * density;
            boolean inLeaderboard = x >= leaderboardLeft && x <= leaderboardLeft + leaderboardWidth && y >= leaderboardTop && y <= leaderboardTop + visibleHeight;
            if (inLeaderboard) {
                if (action == MotionEvent.ACTION_DOWN) {
                    leaderboardLastTouchY = y;
                } else if (action == MotionEvent.ACTION_MOVE && leaderboardLastTouchY >= 0) {
                    float dy = y - leaderboardLastTouchY;
                    leaderboardScrollOffset += dy;
                    leaderboardScrollOffset = Math.max(-leaderboardMaxScroll, Math.min(0, leaderboardScrollOffset));
                    leaderboardLastTouchY = y;
                    return true;
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    leaderboardLastTouchY = -1;
                }
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
                if (exitButtonBounds.contains(x, y)) {
                    // Exit to main menu with safety checks
                    try {
                        Activity activity = (Activity) getContext();
                        if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                            activity.finish();
                        }
                    } catch (Exception e) {
                        Log.e("GameView", "Error finishing activity: " + e.getMessage(), e);
                    }
                    return true;
                } else if (returnButtonBounds.contains(x, y)) {
                    // Check if player is dead during boss phase or game is over - prevent returning to game
                    if ((isBossPhaseActive && humanPlayer.state.equals("death")) || isGameOver) {
                        // Don't allow returning to game if player is dead during boss phase or game is over
                        return true;
                    }

                    // Return to game (only if not dead during boss phase and game is not over)
                    showPauseMenu = false;
                    return true;
                }
            }
            return true; // Block other touches while menu is up
        }

        // Check for pause button click
        if (action == MotionEvent.ACTION_DOWN && pauseButtonBounds.contains(x, y)) {
            showPauseMenu = true;
            return true;
        }

        // Handle game controls
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (shootButton.contains(x, y)) {
                touchedShootButton = true;
            } else if (switchButton.contains(x, y)) {
                switchWeapon(humanPlayer);
            } else if (movementJoystick.isTouched(x, y)) {
                movementJoystick.pointerId = pointerId;
                movementJoystick.update(x, y);
            } else if (lookJoystick.isTouched(x, y)) {
                lookJoystick.pointerId = pointerId;
                lookJoystick.update(x, y);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                pointerId = event.getPointerId(i);
                x = event.getX(i);
                y = event.getY(i);
                if (movementJoystick.pointerId == pointerId) {
                    movementJoystick.update(x, y);
                }
                if (lookJoystick.pointerId == pointerId) {
                    lookJoystick.update(x, y);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            if (movementJoystick.pointerId == pointerId) {
                movementJoystick.reset();
                movementJoystick.pointerId = -1;
            }
            if (lookJoystick.pointerId == pointerId) {
                lookJoystick.reset();
                lookJoystick.pointerId = -1;
            }
            if (touchedShootButton) {
                touchedShootButton = false;
                performClick();
            }
        }
        return true;
    }

    // Add this new method after onTouchEvent
    private void switchWeapon(Player p) {
        int nextWeapon;
        switch (p.getWeaponType()) {
            case WEAPON_PISTOL:
                if (p.smgMachinegunAmmo >= 1) nextWeapon = WEAPON_SMG;
                else if (p.shotgunAmmo >= 2) nextWeapon = WEAPON_SHOTGUN;
                else if (p.smgMachinegunAmmo >= 1) nextWeapon = WEAPON_MACHINEGUN;
                else nextWeapon = WEAPON_PISTOL;
                break;
            case WEAPON_SMG:
                if (p.shotgunAmmo >= 2) nextWeapon = WEAPON_SHOTGUN;
                else if (p.smgMachinegunAmmo >= 1) nextWeapon = WEAPON_MACHINEGUN;
                else nextWeapon = WEAPON_PISTOL;
                break;
            case WEAPON_SHOTGUN:
                if (p.smgMachinegunAmmo >= 1) nextWeapon = WEAPON_MACHINEGUN;
                else nextWeapon = WEAPON_PISTOL;
                break;
            default:
                nextWeapon = WEAPON_PISTOL;
                break;
        }
        p.setWeaponType(nextWeapon);
        Log.d("GameView", (p.isAI ? "AI" : "Player") + " switched to weapon type: " + nextWeapon);
    }

    private void updateAIDamageReduction(Player ai) {
        // Scale damage reduction based on armor levels
        if (ai.armor > 50) {
            ai.damageReduction = 0.50; // 50% for armor > 50
        } else if (ai.armor > 0) {
            ai.damageReduction = 0.25; // 25% for armor 1-50
        } else {
            ai.damageReduction = 0.0; // No reduction at 0 armor
        }
    }

    /**
     * Special AI behavior during boss phase
     * - Keep distance at maximum weapon range
     * - Dodge boss projectiles
     * - Sprint away from boss when needed
     * - Find opportunities to attack
     * - Adjust bravery based on health and armor levels
     */
    private void updateAIBossPhase(Player p) {
        // Reset movement values
        p.dx = 0;
        p.dz = 0;

        // Calculate distance to Tyrant
        double dx = tyrant.x - p.x;
        double dz = tyrant.z - p.z;
        double distanceToTyrant = Math.sqrt(dx * dx + dz * dz);

        // Face the Tyrant
        p.yaw = Math.toDegrees(Math.atan2(dz, dx));
        p.yaw = (p.yaw % 360 + 360) % 360;

        // Calculate bravery score based on health and armor
        double healthRatio = p.health / 200.0; // Using max health of 200 during boss phase
        double armorRatio = p.armor / 200.0;  // Using max armor of 200 during boss phase

        // Bravery score: weighted combination of health and armor (armor has more weight)
        double braveryScore = (healthRatio * 0.4 + armorRatio * 0.6);

        // Get maximum weapon range based on weapon type
        double maxWeaponRange = getWeaponRange(p.getWeaponType());

        // Adjust optimal range based on bravery - braver AIs will get closer
        double optimalRange = maxWeaponRange * (0.8 - (braveryScore * 0.3)); // Range from 50% to 80% of max range

        // Check if any Tyrant projectiles are nearby and need to be dodged
        boolean needToDodge = false;
        double closestProjectileDistance = Double.MAX_VALUE;
        double dodgeDirectionX = 0;
        double dodgeDirectionZ = 0;

        for (Projectile proj : tyrant.projectiles) {
            if (!proj.active) continue;

            double projDx = proj.x - p.x;
            double projDz = proj.z - p.z;
            double projDistance = Math.sqrt(projDx * projDx + projDz * projDz);

            // If projectile is close and coming toward AI, dodge it
            if (projDistance < 3.0) {
                double projAngle = Math.atan2(projDz, projDx);
                double aiToTyrantAngle = Math.atan2(dz, dx);
                double angleDiff = Math.abs(projAngle - aiToTyrantAngle);

                // If projectile is coming toward AI (angle difference < 90 degrees)
                if (angleDiff < Math.PI/2 || angleDiff > 3*Math.PI/2) {
                    needToDodge = true;
                    if (projDistance < closestProjectileDistance) {
                        closestProjectileDistance = projDistance;
                        // Dodge perpendicular to projectile direction
                        dodgeDirectionX = -projDz;
                        dodgeDirectionZ = projDx;
                        // Randomize dodge direction (left or right)
                        if (random.nextBoolean()) {
                            dodgeDirectionX = -dodgeDirectionX;
                            dodgeDirectionZ = -dodgeDirectionZ;
                        }
                    }
                }
            }
        }

        // Determine AI behavior based on health, armor, and situation
        // Adjust retreat threshold based on bravery - braver AIs will retreat at lower health
        double retreatThreshold = 0.3 - (braveryScore * 0.2); // Range from 0.1 to 0.3
        retreatThreshold = Math.max(0.1, retreatThreshold); // Ensure minimum threshold of 0.1

        if (needToDodge) {
            // Dodge projectiles with high priority, but with reduced dodge speed
            double dodgeMag = Math.sqrt(dodgeDirectionX * dodgeDirectionX + dodgeDirectionZ * dodgeDirectionZ);
            if (dodgeMag > 0) {
                // Reduced dodge speed for all AIs (nerfed from previous values)
                double dodgeSpeed = 0.8 - (braveryScore * 0.3); // Range from 0.5 to 0.8 (reduced from 1.0-1.5)
                dodgeSpeed = Math.max(0.5, dodgeSpeed); // Ensure minimum dodge speed (reduced from 1.0)
                p.dx = dodgeDirectionX / dodgeMag * dodgeSpeed;
                p.dz = dodgeDirectionZ / dodgeMag * dodgeSpeed;
            }
        } else if (healthRatio < retreatThreshold) {
            // Low health: sprint away from Tyrant to find health/armor
            // Braver AIs retreat less aggressively

            // Find a safe retreat point away from the Tyrant
            // Calculate a point in the opposite direction from the Tyrant
            double retreatDx = p.x - tyrant.x;
            double retreatDz = p.z - tyrant.z;
            double mag = Math.sqrt(retreatDx * retreatDx + retreatDz * retreatDz);

            if (mag > 0) {
                // Normalize and scale to find a target point to retreat to
                double normalizedDx = retreatDx / mag;
                double normalizedDz = retreatDz / mag;

                // Find a point 10 cells away in the retreat direction
                int targetX = (int)(p.x + normalizedDx * 10);
                int targetZ = (int)(p.z + normalizedDz * 10);

                // Ensure target is within map bounds
                targetX = Math.max(1, Math.min(MAP_WIDTH - 2, targetX));
                targetZ = Math.max(1, Math.min(MAP_HEIGHT - 2, targetZ));

                // Use pathfinding to find a path to the retreat point
                List<Node> path = findPath((int)p.x, (int)p.z, targetX, targetZ);

                if (path != null && path.size() > 1) {
                    // Get the next node in the path
                    Node nextNode = path.get(1);

                    // Calculate direction to the next node
                    double moveDx = nextNode.x + 0.5 - p.x;
                    double moveDz = nextNode.y + 0.5 - p.z;
                    double nodeMag = Math.sqrt(moveDx * moveDx + moveDz * moveDz);

                    if (nodeMag > 0) {
                        double retreatSpeed = 1.2 - (braveryScore * 0.4); // Range from 0.8 to 1.2
                        retreatSpeed = Math.max(0.8, retreatSpeed); // Ensure minimum retreat speed
                        p.dx = moveDx / nodeMag * retreatSpeed;
                        p.dz = moveDz / nodeMag * retreatSpeed;
                    }
                } else {
                    // Fallback to direct retreat if pathfinding fails
                    double retreatSpeed = 1.2 - (braveryScore * 0.4); // Range from 0.8 to 1.2
                    retreatSpeed = Math.max(0.8, retreatSpeed); // Ensure minimum retreat speed
                    p.dx = normalizedDx * retreatSpeed;
                    p.dz = normalizedDz * retreatSpeed;
                }
            }
        } else if (distanceToTyrant < optimalRange * (0.7 - (braveryScore * 0.2))) { // Braver AIs tolerate being closer
            // Too close: back away to optimal range, but braver AIs back away more slowly
            double retreatDx = p.x - tyrant.x;
            double retreatDz = p.z - tyrant.z;
            double mag = Math.sqrt(retreatDx * retreatDx + retreatDz * retreatDz);
            if (mag > 0) {
                double backSpeed = 1.0 - (braveryScore * 0.4); // Range from 0.6 to 1.0
                backSpeed = Math.max(0.6, backSpeed); // Ensure minimum back speed
                p.dx = retreatDx / mag * backSpeed;
                p.dz = retreatDz / mag * backSpeed;
            }
        } else if (distanceToTyrant > optimalRange * (1.3 - (braveryScore * 0.2))) { // Braver AIs are more aggressive about closing distance
            // Too far: move closer to optimal range, braver AIs approach faster
            // Use pathfinding to navigate around walls
            int aiX = (int)p.x;
            int aiZ = (int)p.z;
            int tyrantX = (int)tyrant.x;
            int tyrantZ = (int)tyrant.z;

            // Use A* pathfinding to find a path to the Tyrant
            List<Node> path = findPath(aiX, aiZ, tyrantX, tyrantZ);

            if (path != null && path.size() > 1) {
                // Get the next node in the path
                Node nextNode = path.get(1); // Index 0 is current position, 1 is next step

                // Calculate direction to the next node
                double moveDx = nextNode.x + 0.5 - p.x; // +0.5 to aim for center of cell
                double moveDz = nextNode.y + 0.5 - p.z;
                double mag = Math.sqrt(moveDx * moveDx + moveDz * moveDz);

                if (mag > 0) {
                    double approachSpeed = 0.5 + (braveryScore * 0.5); // Range from 0.5 to 1.0
                    p.dx = moveDx / mag * approachSpeed;
                    p.dz = moveDz / mag * approachSpeed;
                }
            } else {
                // Fallback to direct approach if pathfinding fails
                double approachSpeed = 0.5 + (braveryScore * 0.5); // Range from 0.5 to 1.0
                double approachDx = dx / distanceToTyrant * approachSpeed;
                double approachDz = dz / distanceToTyrant * approachSpeed;
                p.dx = approachDx;
                p.dz = approachDz;
            }
        } else {
            // At good range: strafe and attack, braver AIs strafe more aggressively
            double strafeSpeed = 0.5 + (braveryScore * 0.3); // Range from 0.5 to 0.8
            double strafeAngle = Math.toRadians(p.yaw + 90 * (random.nextDouble() > 0.5 ? 1 : -1));
            p.dx = Math.cos(strafeAngle) * strafeSpeed;
            p.dz = Math.sin(strafeAngle) * strafeSpeed;
        }

        // Fire at Tyrant if in range and cooldown is ready
        if (p.cooldown <= 0 && distanceToTyrant <= maxWeaponRange && isVisible(p, tyrant.x, tyrant.z)) {
            // Base firing probability increases with bravery
            double firingProbability = 0.1 + (braveryScore * 0.2); // Range from 0.1 to 0.3

            // Increase firing probability when at optimal range
            if (distanceToTyrant <= optimalRange * (1.1 - (braveryScore * 0.1)) &&
                distanceToTyrant >= optimalRange * (0.9 - (braveryScore * 0.1))) {
                // Braver AIs are more likely to fire when in optimal range
                firingProbability = 0.3 + (braveryScore * 0.3); // Range from 0.3 to 0.6
            }

            // Increase firing probability when Tyrant is in pain
            if (tyrant.state.equals("pain")) {
                // Braver AIs are much more aggressive when Tyrant is vulnerable
                firingProbability *= 2.0 + braveryScore; // Range from 2.0x to 3.0x multiplier
            }

            // Braver AIs are more likely to take shots even when not in perfect position
            if (random.nextDouble() < firingProbability) {
                // Fire weapon at Tyrant
                playWeaponFireEffects(p);

                // Calculate damage based on weapon and distance
                int damage = getWeaponDamage(p.getWeaponType(), distanceToTyrant);
                if (damage > 0) {
                    applyDamageToTyrant(damage, p);
                }

                // Set cooldown and state
                p.state = "firing";
                p.stateTimer = getWeaponFiringDuration(p.getWeaponType());

                // Braver AIs recover faster from firing (shorter cooldown)
                double cooldownReduction = 1.0 - (braveryScore * 0.3); // Range from 0.7 to 1.0
                p.cooldown = getWeaponCooldown(p.getWeaponType()) * cooldownReduction;
            }
        }

        // Apply speed factor - braver AIs move faster
        double braveSpeedBonus = 1.2 + (braveryScore * 0.4); // Range from 1.2 to 1.6
        p.dx *= AI_SPEED_FACTOR * braveSpeedBonus;
        p.dz *= AI_SPEED_FACTOR * braveSpeedBonus;

        // Log bravery info for debugging (uncomment if needed)
        // Log.d("GameView", p.name + " bravery: " + String.format("%.2f", braveryScore) +
        //     " (health: " + String.format("%.0f", p.health) +
        //     ", armor: " + String.format("%.0f", p.armor) + ")");

        updatePlayer(p);
    }

    /**
     * Applies damage to a player
     * @param player The player to apply damage to
     * @param damage Amount of damage to apply
     */
    private void applyDamageToPlayer(Player player, int damage) {
        if (player.state.equals("death") || isGameOver) return;

        // If player is invincible and it's the human player, no damage
        if (player == humanPlayer && isPlayerInvincible) return;

        // Calculate damage reduction from armor
        double reduction = player.damageReduction;
        if (player.armor <= 0) {
            reduction = 0.0;
            player.damageReduction = 0.0;
        }

        // Apply damage reduction to base damage
        double actualDamage = damage * (1.0 - reduction);

        // Handle armor damage first
        double armorDamage = Math.min(actualDamage, player.armor);
        player.armor -= armorDamage;
        actualDamage -= armorDamage;

        // Update AI damage reduction after armor change
        if (player.isAI) {
            updateAIDamageReduction(player);
        }

        // Apply remaining damage to health
        if (actualDamage > 0) {
            player.health -= actualDamage;
            if (player == humanPlayer) {
                soundManager.playPlayerHurtSound();
                damageFlashTimer = DAMAGE_FLASH_DURATION;
            }
        }

        // Handle death state
        if (player.health <= 0) {
            player.health = 0;
            player.state = "death";
            player.stateTimer = DEATH_FADE_DURATION;
            player.despawnTimer = 0; // Reset despawn timer when player enters death state

            if (player == humanPlayer) {
                deathFadeTimer = DEATH_FADE_DURATION;
                soundManager.playPlayerDeathSound();

                // If player dies during boss phase, determine winner by score
                if (isBossPhaseActive) {
                    // Set game over flag immediately to prevent pause menu exploit
                    isGameOver = true;
                    // Add small delay to ensure all game state is properly updated before determining winner
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                determineWinnerByScoreWithFailMessage();
                            } catch (Exception e) {
                                Log.e("GameView", "Error determining winner after player death: " + e.getMessage(), e);
                                // Fallback: just show pause menu with disabled return button
                                showPauseMenu = true;
                            }
                        }
                    }, 100); // 100ms delay
                }
            } else if (player.isAI) {
                soundManager.playAiPlayerPainSound(humanPlayer.x, humanPlayer.z, player.x, player.z);
            }
        } else {
            // Handle pain state with armor-based reduction
            double painChance = 0.3; // Base 30% chance
            if (random.nextDouble() < painChance) {
                player.state = "pain";
                // Pain duration is reduced by armor's damage reduction
                double reducedDuration = PAIN_DURATION * (1.0 - player.damageReduction);
                player.stateTimer = reducedDuration;

                // Apply stun flash effect if it's the player
                if (player == humanPlayer) {
                    stunFlashTimer = reducedDuration;
                    soundManager.playPlayerPainSound();
                } else if (player.isAI) {
                    soundManager.playAiPlayerPainSound(humanPlayer.x, humanPlayer.z, player.x, player.z);
                }
            }
        }
    }

    /**
     * Applies damage to the Tyrant boss
     * @param damage Amount of damage to apply
     * @param shooter The player who dealt the damage (can be null for environmental damage)
     */
    private void applyDamageToTyrant(int damage, Player shooter) {
        if (!tyrantSpawned || tyrant == null || tyrant.state.equals("death") || isGameOver) return;

        // Apply damage reduction
        double actualDamage = damage * (1.0 - tyrant.damageReduction);
        int damageToArmor = (int) Math.min(tyrant.armor, actualDamage * 0.8);
        int damageToHealth = (int) (actualDamage - damageToArmor);

        tyrant.armor -= damageToArmor;
        tyrant.health -= damageToHealth;

        // Create blood particles when health is being damaged (armor depleted)
        if (damageToHealth > 0) {
            createBloodParticles(tyrant.x, tyrant.y + 0.5, tyrant.z, damageToHealth);
        }

        // Check for death
        if (tyrant.health <= 0) {
            tyrant.health = 0;
            tyrant.state = "death";
            tyrant.stateTimer = DEATH_FADE_DURATION;

            // Play death sound
            soundManager.playTyrantDeathSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);

            // Handle win condition based on who killed the Tyrant
            // Use delayed execution to ensure all game state is properly updated
            final Player finalShooter = shooter;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (finalShooter != null) {
                            // If human player killed Tyrant, they automatically win
                            if (finalShooter == humanPlayer) {
                                declareWinner(humanPlayer, "You have defeated the Tyrant, you have passed the Trial");
                            } else {
                                // If AI killed Tyrant, that AI wins
                                declareWinner(finalShooter, finalShooter.name + " has passed the trial");
                            }
                        } else {
                            // If no specific shooter (environmental damage), the highest scoring player wins
                            determineWinnerByScore("The Tyrant has been defeated!");
                        }
                    } catch (Exception e) {
                        Log.e("GameView", "Error determining winner after Tyrant death: " + e.getMessage(), e);
                        // Fallback: show pause menu with game over state
                        isGameOver = true;
                        showPauseMenu = true;
                    }
                }
            }, (long)(DEATH_FADE_DURATION * 1000)); // Wait for full death animation (5 seconds) so player can enjoy it
        } else {
            // Check for pain state with Tyrant's pain tolerance
            double painChance = 0.3; // Base 30% chance
            if (random.nextDouble() < painChance) {
                // Apply Tyrant's pain tolerance (80% chance to resist pain)
                if (random.nextDouble() >= TYRANT_PAIN_TOLERANCE) {
                    tyrant.state = "pain";
                    tyrant.stateTimer = PAIN_DURATION;

                    // Play pain sound
                    soundManager.playTyrantPainSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);
                }
            }
        }
    }

    /**
     * Updates all blood particles
     */
    private void updateBloodParticles() {
        // Update and remove dead particles
        for (int i = bloodParticles.size() - 1; i >= 0; i--) {
            BloodParticle particle = bloodParticles.get(i);
            particle.update();

            if (!particle.isAlive()) {
                bloodParticles.remove(i);
            }
        }
    }

    /**
     * Creates blood particles when Tyrant takes health damage
     * @param x X position of the Tyrant
     * @param y Y position of the Tyrant (elevated)
     * @param z Z position of the Tyrant
     * @param damage Amount of damage taken (scales particle count)
     */
    private void createBloodParticles(double x, double y, double z, int damage) {
        // Scale particle count based on damage (1-3 particles per damage point)
        int particleCount = Math.min(damage * 2, 30); // Cap at 30 particles for performance

        for (int i = 0; i < particleCount; i++) {
            // Random direction for particle spread
            double angle = random.nextDouble() * 2 * Math.PI;
            double speed = 2.0 + random.nextDouble() * 3.0; // Random speed 2-5 units/sec
            double upwardSpeed = 1.0 + random.nextDouble() * 2.0; // Random upward velocity

            double dx = Math.cos(angle) * speed;
            double dy = upwardSpeed;
            double dz = Math.sin(angle) * speed;

            // Random particle size based on damage (bigger damage = bigger particles)
            int size = Math.max(2, Math.min(8, damage / 5 + random.nextInt(3)));

            // Random life duration (1-3 seconds)
            double life = 1.0 + random.nextDouble() * 2.0;

            bloodParticles.add(new BloodParticle(x, y, z, dx, dy, dz, life, size));
        }
    }

    /**
     * Overloaded method for backward compatibility
     */
    private void applyDamageToTyrant(int damage) {
        applyDamageToTyrant(damage, null);
    }

    /**
     * Activates the boss phase when the timer reaches zero.
     * - Overheals all AI players to 200 health and 200 armor
     * - Respawns all dead players
     * - Makes all players allies (can't damage each other)
     * - Spawns the Tyrant boss in the largest open space
     */
    private void activateBossPhase() {
        if (bossPhaseInitialized) return;

        try {
            Log.d("GameView", "Boss phase activated!");
            isBossPhaseActive = true;
            bossPhaseInitialized = true;

            // Overheal all AI players to 200 health and 200 armor
            for (Player p : players) {
                if (p.isAI) {
                    p.health = 200;
                    p.armor = 200;
                    p.damageReduction = 0.50;

                    // If AI is dead, respawn immediately
                    if (p.state.equals("death") || p.state.equals("respawn_cooldown")) {
                        p.state = "idle";
                        p.stateTimer = 0;
                    }
                } else if (p == humanPlayer) {
                    // If player is dead, respawn immediately
                    if (p.state.equals("death") || p.state.equals("respawn_cooldown")) {
                        respawnPlayer(p);
                    }
                }
            }

            // Spawn the Tyrant boss in the largest open space
            spawnTyrant();

            // Play the Tyrant call sound
            if (soundManager != null && tyrant != null) {
                soundManager.playTyrantCallSound(humanPlayer.x, humanPlayer.z, tyrant.x, tyrant.z);
            }
        } catch (Exception e) {
            // Log the error but don't crash
            Log.e("GameView", "Error activating boss phase: " + e.getMessage(), e);
            // Reset boss phase flags to allow retry
            isBossPhaseActive = false;
            bossPhaseInitialized = false;
        }
    }

    /**
     * Spawns the Tyrant boss in the largest open space in the map
     */
    private void spawnTyrant() {
        try {
            // Find the largest open space in the map
            int[] spawnPoint = findLargestOpenSpace();

            // Validate spawn point
            if (spawnPoint == null || spawnPoint.length < 2) {
                Log.e("GameView", "Invalid spawn point returned, using fallback");
                spawnPoint = new int[]{MAP_WIDTH / 2, MAP_HEIGHT / 2};
            }

            // Ensure spawn point is within map bounds
            int x = Math.max(1, Math.min(MAP_WIDTH - 2, spawnPoint[0]));
            int z = Math.max(1, Math.min(MAP_HEIGHT - 2, spawnPoint[1]));

            // Ensure spawn point is in an empty cell
            if (grid[x][z] != 0) {
                // Find nearest empty cell
                for (int radius = 1; radius < 10; radius++) {
                    boolean found = false;
                    for (int dx = -radius; dx <= radius && !found; dx++) {
                        for (int dz = -radius; dz <= radius && !found; dz++) {
                            int nx = x + dx;
                            int nz = z + dz;
                            if (nx > 0 && nx < MAP_WIDTH - 1 && nz > 0 && nz < MAP_HEIGHT - 1 && grid[nx][nz] == 0) {
                                x = nx;
                                z = nz;
                                found = true;
                                break;
                            }
                        }
                    }
                    if (found) break;
                }
            }

            // Create the Tyrant
            tyrant = new Tyrant(x + 0.5, z + 0.5);
            tyrantSpawned = true;

            Log.d("GameView", "Tyrant spawned at (" + tyrant.x + ", " + tyrant.z + ")");
        } catch (Exception e) {
            Log.e("GameView", "Error spawning Tyrant: " + e.getMessage(), e);
            // Create Tyrant at a safe default location
            try {
                tyrant = new Tyrant(MAP_WIDTH / 2 + 0.5, MAP_HEIGHT / 2 + 0.5);
                tyrantSpawned = true;
                Log.d("GameView", "Tyrant spawned at fallback location");
            } catch (Exception ex) {
                Log.e("GameView", "Failed to spawn Tyrant even at fallback location", ex);
                tyrantSpawned = false;
            }
        }
    }

    public void setMaxPlayers(int maxPlayers) {
        // Ensure at least two players (1 human + 1 AI)
        desiredMaxPlayers = Math.max(2, maxPlayers);
        maxPlayers = desiredMaxPlayers;

        // Calculate how many AI players we should have
        int targetAiCount = maxPlayers - 1; // Subtract 1 for the human player

        // Remove excess AI players if necessary
        while (players.size() - 1 > targetAiCount) { // -1 to account for human player
            for (int i = players.size() - 1; i >= 0; i--) {
                if (players.get(i).isAI) {
                    players.remove(i);
                    break;
                }
            }
        }

        // Add AI players if needed
        while (players.size() - 1 < targetAiCount) { // -1 to account for human player
            // Find a safe spawn point for the new AI
            int[] spawnPoint = findSafeSpawnPoint();
            if (spawnPoint != null) {
                Player aiPlayer = new Player(spawnPoint[0] + 0.5, spawnPoint[1] + 0.5, true);
                aiPlayer.armor = 100;
                aiPlayer.damageReduction = 0.50;

                // Assign random weapon
                int weaponRoll = random.nextInt(100);
                if (weaponRoll < 10) {
                    aiPlayer.setWeaponType(WEAPON_PISTOL);
                } else if (weaponRoll < 40) {
                    aiPlayer.setWeaponType(WEAPON_SMG);
                    aiPlayer.smgMachinegunAmmo = Integer.MAX_VALUE;
                } else if (weaponRoll < 70) {
                    aiPlayer.setWeaponType(WEAPON_SHOTGUN);
                    aiPlayer.shotgunAmmo = Integer.MAX_VALUE;
                } else {
                    aiPlayer.setWeaponType(WEAPON_MACHINEGUN);
                    aiPlayer.smgMachinegunAmmo = Integer.MAX_VALUE;
                }

                players.add(aiPlayer);
                Log.d("GameView", "New AI added at (" + spawnPoint[0] + ", " + spawnPoint[1] +
                    ") with weapon type: " + aiPlayer.getWeaponType() +
                    ". Total players: " + players.size());
            }
        }
    }

    public void setGameDuration(long durationMs) {
        // Ensure minimum duration of 5 minutes
        long minDuration = 5 * 60 * 1000L;
        gameDurationMs = Math.max(minDuration, durationMs);
        // Reset the timer
        gameStartTime = System.currentTimeMillis();
        timeRemainingMs = gameDurationMs;
        Log.d("GameView", "Game duration set to " + (gameDurationMs / 60000) + " minutes");
    }

    private int[] findSafeSpawnPoint() {
        Random random = new Random();
        int maxAttempts = 100;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            int x = random.nextInt(MAP_WIDTH);
            int z = random.nextInt(MAP_HEIGHT);

            if (isSafeSpawn(x, z)) {
                return new int[]{x, z};
            }
        }
        return null;
    }

    /**
     * Finds the largest open space in the map for spawning the Tyrant boss
     * @return int[] with x,z coordinates of the center of the largest open space
     */
    private int[] findLargestOpenSpace() {
        try {
            int bestX = -1;
            int bestZ = -1;
            int maxOpenArea = 0;

            // Use a smaller search radius to avoid potential performance issues
            int searchRadius = 5;

            // Scan the map to find the largest open area
            for (int x = searchRadius; x < MAP_WIDTH - searchRadius; x += 2) {  // Skip every other cell for performance
                for (int z = searchRadius; z < MAP_HEIGHT - searchRadius; z += 2) {
                    try {
                        if (grid[x][z] == 0) {
                            int openArea = calculateOpenArea(x, z, searchRadius);
                            if (openArea > maxOpenArea) {
                                maxOpenArea = openArea;
                                bestX = x;
                                bestZ = z;
                            }
                        }
                    } catch (Exception e) {
                        // Skip this cell if there's an error
                        Log.w("GameView", "Error checking cell at " + x + "," + z + ": " + e.getMessage());
                    }
                }
            }

            if (bestX == -1 || bestZ == -1 || maxOpenArea < 10) {
                // If no good spot found or area is too small, try a simpler approach
                Log.d("GameView", "No suitable large open area found, using fallback method");
                return findSimpleOpenSpace();
            }

            Log.d("GameView", "Found open area with size " + maxOpenArea + " at " + bestX + "," + bestZ);
            return new int[]{bestX, bestZ};
        } catch (Exception e) {
            Log.e("GameView", "Error in findLargestOpenSpace: " + e.getMessage(), e);
            return findSimpleOpenSpace();
        }
    }

    /**
     * Simpler fallback method to find an open space
     * @return int[] with x,z coordinates of an open space
     */
    private int[] findSimpleOpenSpace() {
        try {
            // Try to find any open space away from walls
            for (int x = 10; x < MAP_WIDTH - 10; x += 5) {
                for (int z = 10; z < MAP_HEIGHT - 10; z += 5) {
                    if (grid[x][z] == 0 &&
                        grid[x+1][z] == 0 &&
                        grid[x][z+1] == 0 &&
                        grid[x-1][z] == 0 &&
                        grid[x][z-1] == 0) {
                        return new int[]{x, z};
                    }
                }
            }

            // If still not found, try a more exhaustive search
            for (int x = 5; x < MAP_WIDTH - 5; x++) {
                for (int z = 5; z < MAP_HEIGHT - 5; z++) {
                    if (grid[x][z] == 0) {
                        return new int[]{x, z};
                    }
                }
            }
        } catch (Exception e) {
            Log.e("GameView", "Error in findSimpleOpenSpace: " + e.getMessage(), e);
        }

        // Last resort fallback
        return new int[]{MAP_WIDTH / 2, MAP_HEIGHT / 2};
    }

    /**
     * Calculates the open area around a point
     * @param centerX center X coordinate
     * @param centerZ center Z coordinate
     * @param radius radius to check
     * @return number of empty cells in the area
     */
    private int calculateOpenArea(int centerX, int centerZ, int radius) {
        try {
            // Validate input parameters
            if (centerX < 0 || centerX >= MAP_WIDTH || centerZ < 0 || centerZ >= MAP_HEIGHT) {
                Log.w("GameView", "Invalid center coordinates for calculateOpenArea: " + centerX + "," + centerZ);
                return 0;
            }

            // Limit radius to avoid performance issues
            int safeRadius = Math.min(radius, 10);
            int openCount = 0;

            // Calculate bounds with safety checks
            int minX = Math.max(0, centerX - safeRadius);
            int maxX = Math.min(MAP_WIDTH - 1, centerX + safeRadius);
            int minZ = Math.max(0, centerZ - safeRadius);
            int maxZ = Math.min(MAP_HEIGHT - 1, centerZ + safeRadius);

            // Count open cells
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    try {
                        if (grid[x][z] == 0) {
                            openCount++;
                        }
                    } catch (ArrayIndexOutOfBoundsException e) {
                        // Skip this cell if out of bounds
                        Log.w("GameView", "Array index out of bounds at " + x + "," + z);
                    }
                }
            }

            return openCount;
        } catch (Exception e) {
            Log.e("GameView", "Error in calculateOpenArea: " + e.getMessage(), e);
            return 0;
        }
    }

    public SoundManager getSoundManager() {
        return soundManager;
    }

    private void renderPauseMenu(Canvas canvas) {
        // Dim background
        Paint dimPaint = new Paint();
        dimPaint.setColor(0xAA000000);
        canvas.drawRect(0, 0, screenWidth, screenHeight, dimPaint);
        // Draw 'Return to Game' button (top left)
        float btnWidth = Math.max(0.32f * screenWidth, 180 * density);
        float btnHeight = Math.max(0.08f * screenHeight, 48 * density);
        returnButtonBounds = new RectF(16 * density, 16 * density, 16 * density + btnWidth, 16 * density + btnHeight);
        Paint btnPaint = new Paint();

        // Check if button should be disabled (player is dead during boss phase or game is over)
        boolean buttonDisabled = (isBossPhaseActive && humanPlayer.state.equals("death")) || isGameOver;

        // Use darker color for disabled button
        btnPaint.setColor(buttonDisabled ? 0xFF222222 : 0xFF444444);
        canvas.drawRoundRect(returnButtonBounds, 16 * density, 16 * density, btnPaint);

        Paint textPaint = new Paint();
        // Use gray text for disabled button
        textPaint.setColor(buttonDisabled ? 0xFF888888 : 0xFFFFFFFF);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.LEFT);

        // Responsive font size for button
        float maxTextSize = btnHeight * 0.6f;
        textPaint.setTextSize(maxTextSize);

        // Change text based on game state
        String btnText;
        if (isGameOver) {
            btnText = "Game Over";
        } else if (isBossPhaseActive && humanPlayer.state.equals("death")) {
            btnText = "You Died";
        } else {
            btnText = "Return to Game";
        }

        // Fit text to button width
        float textWidth = textPaint.measureText(btnText);
        while (textWidth > btnWidth - 32 * density && textPaint.getTextSize() > 12 * density) {
            textPaint.setTextSize(textPaint.getTextSize() - 1);
            textWidth = textPaint.measureText(btnText);
        }

        canvas.drawText(btnText, returnButtonBounds.left + 16 * density, returnButtonBounds.bottom - btnHeight * 0.3f, textPaint);
        // Draw exit button (bottom left)
        if (exitButtonBitmap != null) {
            canvas.drawBitmap(exitButtonBitmap, null, exitButtonBounds, null);
        } else {
            // Fallback: draw a red X
            Paint xPaint = new Paint();
            xPaint.setColor(0xFFFF4444);
            xPaint.setStrokeWidth(8 * density);
            canvas.drawLine(exitButtonBounds.left, exitButtonBounds.top, exitButtonBounds.right, exitButtonBounds.bottom, xPaint);
            canvas.drawLine(exitButtonBounds.left, exitButtonBounds.bottom, exitButtonBounds.right, exitButtonBounds.top, xPaint);
        }

        // Draw win message in the center of the pause menu if game is over
        if (isGameOver && gameWinner != null) {
            Paint winPaint = new Paint();
            winPaint.setColor(0xFFFFD700); // Gold color
            winPaint.setTextAlign(Paint.Align.CENTER);
            winPaint.setFakeBoldText(true);

            // Calculate available space for the message
            float leaderboardWidth = Math.max(0.45f * screenWidth, 260 * density);
            float leaderboardLeft = screenWidth - leaderboardWidth - 0.03f * screenWidth;
            float availableWidth = leaderboardLeft - 32 * density; // Leave some margin

            // Position the message in the center-left area, below the return button
            float messageX = availableWidth / 2;
            float messageY = screenHeight / 2; // Center vertically

            // Adjust font size to fit the available width
            float fontSize = Math.min(28 * density, availableWidth / 15); // Responsive font size
            winPaint.setTextSize(fontSize);

            String winMessage = winReason;

            // Handle text wrapping if the message is too long
            float messageWidth = winPaint.measureText(winMessage);
            if (messageWidth > availableWidth) {
                // Try to break the message into multiple lines
                String[] words = winMessage.split(" ");
                StringBuilder line1 = new StringBuilder();
                StringBuilder line2 = new StringBuilder();

                boolean firstLine = true;
                for (String word : words) {
                    String testLine = (firstLine ? line1 : line2).toString();
                    if (!testLine.isEmpty()) testLine += " ";
                    testLine += word;

                    if (winPaint.measureText(testLine) <= availableWidth) {
                        if (firstLine) {
                            line1.append(line1.length() > 0 ? " " : "").append(word);
                        } else {
                            line2.append(line2.length() > 0 ? " " : "").append(word);
                        }
                    } else {
                        if (firstLine) {
                            firstLine = false;
                            line2.append(word);
                        } else {
                            // If even the second line is too long, reduce font size
                            fontSize *= 0.9f;
                            winPaint.setTextSize(fontSize);
                            line2.append(line2.length() > 0 ? " " : "").append(word);
                        }
                    }
                }

                // Draw the lines
                if (line1.length() > 0) {
                    canvas.drawText(line1.toString(), messageX, messageY - fontSize / 2, winPaint);
                }
                if (line2.length() > 0) {
                    canvas.drawText(line2.toString(), messageX, messageY + fontSize / 2, winPaint);
                }
            } else {
                // Single line message
                canvas.drawText(winMessage, messageX, messageY, winPaint);
            }
        }

        // Draw leaderboard on the right
        renderLeaderboard(canvas);
    }

    private void renderLeaderboard(Canvas canvas) {
        // Responsive scaling
        float leaderboardWidth = Math.max(0.45f * screenWidth, 260 * density);
        float leaderboardLeft = screenWidth - leaderboardWidth - 0.03f * screenWidth;
        float leaderboardTop = 0.06f * screenHeight;
        float rowHeight = Math.max(0.045f * screenHeight, 24 * density);
        float headerHeight = rowHeight * 1.2f;
        Paint bgPaint = new Paint();
        bgPaint.setColor(0xCC222222);
        float visibleRows = (screenHeight - leaderboardTop - 24 * density - headerHeight) / rowHeight;
        float leaderboardHeight = headerHeight + rowHeight * (players.size() + 1) + 24 * density;
        float visibleHeight = headerHeight + rowHeight * visibleRows + 24 * density;
        // Draw background (full area)
        canvas.drawRoundRect(leaderboardLeft, leaderboardTop, leaderboardLeft + leaderboardWidth, leaderboardTop + leaderboardHeight, 24 * density, 24 * density, bgPaint);
        Paint textPaint = new Paint();
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.LEFT);
        float fontSize = rowHeight * 0.6f;
        textPaint.setTextSize(fontSize);
        // Columns: rank, name, K, D, K/D
        float colRank = leaderboardLeft + 12 * density;
        float col1 = leaderboardLeft + 48 * density; // More space for rank
        float col2 = leaderboardLeft + leaderboardWidth * 0.55f;
        float col3 = leaderboardLeft + leaderboardWidth * 0.72f;
        float col4 = leaderboardLeft + leaderboardWidth * 0.82f;
        // Draw header row (always visible, not scrolled)
        textPaint.setColor(0xFFAAAAAA);
        canvas.drawText("#", colRank, leaderboardTop + headerHeight - 10 * density, textPaint);
        canvas.drawText("Name", col1, leaderboardTop + headerHeight - 10 * density, textPaint);
        canvas.drawText("K", col2, leaderboardTop + headerHeight - 10 * density, textPaint);
        canvas.drawText("D", col3, leaderboardTop + headerHeight - 10 * density, textPaint);
        canvas.drawText("K/D", col4, leaderboardTop + headerHeight - 10 * density, textPaint);
        // Sort players by custom score
        List<Player> sorted = new ArrayList<>(players);
        Map<Player, Float> scores = new HashMap<>();
        for (Player p : sorted) {
            int kills = playerKills.get(p);
            int deaths = playerDeaths.get(p);
            float kd = deaths > 0 ? (float) kills / deaths : kills;
            float score = kills * 0.6f - deaths * 0.4f; // 60% kills, 40% (less) deaths
            scores.put(p, score);
        }
        Collections.sort(sorted, (a, b) -> Float.compare(scores.get(b), scores.get(a)));
        // Scrolling
        leaderboardMaxScroll = Math.max(0, rowHeight * (sorted.size() + 1) - (screenHeight - leaderboardTop - headerHeight - 24 * density));
        float yStart = leaderboardTop + headerHeight + leaderboardScrollOffset;
        // Clip and scroll only the player rows
        canvas.save();
        canvas.clipRect(leaderboardLeft, leaderboardTop + headerHeight, leaderboardLeft + leaderboardWidth, leaderboardTop + visibleHeight);
        int row = 0; // Start at row 0 instead of 2
        int rank = 1; // Start at rank 1
        for (Player p : sorted) {
            float y = yStart + rowHeight * row - 10 * density;
            if (y < leaderboardTop + headerHeight - rowHeight) { row++; continue; } // Don't increment rank here
            if (y > leaderboardTop + visibleHeight) break;

            // Highlight the winner in gold if game is over
            if (isGameOver && p == gameWinner) {
                textPaint.setColor(0xFFFFD700); // Gold color
            } else if (p == humanPlayer) {
                textPaint.setColor(0xFF00FFAA);
            } else {
                textPaint.setColor(0xFFFFFFFF);
            }

            int kills = playerKills.get(p);
            int deaths = playerDeaths.get(p);
            float kd = deaths > 0 ? (float) kills / deaths : kills;
            String kdStr = String.format("%.2f", kd);
            textPaint.setFakeBoldText(true);
            canvas.drawText(String.valueOf(rank), colRank, y, textPaint);
            textPaint.setFakeBoldText(false);
            canvas.drawText(p.name, col1, y, textPaint);
            canvas.drawText(String.valueOf(kills), col2, y, textPaint);
            canvas.drawText(String.valueOf(deaths), col3, y, textPaint);
            canvas.drawText(kdStr, col4, y, textPaint);
            row++;
            rank++;
        }
        canvas.restore();
    }

    /**
     * Declares a player as the winner of the game
     * @param winner The player who won
     * @param reason The reason for the win
     */
    private void declareWinner(Player winner, String reason) {
        if (isGameOver) return; // Only set winner once

        try {
            isGameOver = true;
            gameWinner = winner;
            winReason = reason;

            Log.d("GameView", "Game over! Winner: " + (winner == humanPlayer ? "Player" : winner.name) +
                    " - Reason: " + reason);

            // Force pause menu to show the results
            showPauseMenu = true;
        } catch (Exception e) {
            Log.e("GameView", "Error in declareWinner: " + e.getMessage(), e);
            // Ensure game over state is set even if there's an error
            isGameOver = true;
            showPauseMenu = true;
        }
    }

    /**
     * Determines the winner based on player scores
     * @param reason The reason for determining a winner
     */
    private void determineWinnerByScore(String reason) {
        if (isGameOver) return;

        try {
            // Find player with highest score
            Player highestScorer = null;
            float highestScore = -Float.MAX_VALUE;

            for (Player p : players) {
                Integer kills = playerKills.get(p);
                Integer deaths = playerDeaths.get(p);
                if (kills == null) kills = 0;
                if (deaths == null) deaths = 0;

                float score = kills * 0.6f - deaths * 0.4f;

                if (score > highestScore) {
                    highestScore = score;
                    highestScorer = p;
                }
            }

            if (highestScorer != null) {
                declareWinner(highestScorer, reason);
            } else {
                // Fallback: just end the game
                isGameOver = true;
                showPauseMenu = true;
            }
        } catch (Exception e) {
            Log.e("GameView", "Error in determineWinnerByScore: " + e.getMessage(), e);
            // Fallback: just end the game
            isGameOver = true;
            showPauseMenu = true;
        }
    }

    /**
     * Determines the winner based on player scores when player fails the trial
     */
    private void determineWinnerByScoreWithFailMessage() {
        if (isGameOver) return;

        try {
            // Find player with highest score
            Player highestScorer = null;
            float highestScore = -Float.MAX_VALUE;

            for (Player p : players) {
                Integer kills = playerKills.get(p);
                Integer deaths = playerDeaths.get(p);
                if (kills == null) kills = 0;
                if (deaths == null) deaths = 0;

                float score = kills * 0.6f - deaths * 0.4f;

                if (score > highestScore) {
                    highestScore = score;
                    highestScorer = p;
                }
            }

            if (highestScorer != null) {
                String failMessage = "You have failed the trial " + highestScorer.name + " has passed the trial";
                declareWinner(highestScorer, failMessage);
            } else {
                // Fallback: just end the game with a generic message
                isGameOver = true;
                winReason = "You have failed the trial";
                showPauseMenu = true;
            }
        } catch (Exception e) {
            Log.e("GameView", "Error in determineWinnerByScoreWithFailMessage: " + e.getMessage(), e);
            // Fallback: just end the game with a generic message
            isGameOver = true;
            winReason = "You have failed the trial";
            showPauseMenu = true;
        }
    }

}