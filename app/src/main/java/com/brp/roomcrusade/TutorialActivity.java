package com.brp.roomcrusade;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;

public class TutorialActivity extends Activity {
    private static final String TAG = "TutorialActivity";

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
        setContentView(R.layout.activity_tutorial);

        // Initialize exit button
        ImageButton exitButton = findViewById(R.id.exitButton);

        // Set up exit button click listener
        exitButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Exit button clicked - returning to main menu");
                finish();
            }
        });

        Log.d(TAG, "TutorialActivity created and initialized");
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Don't stop the music when pausing the tutorial activity
        // The music should continue playing from the MainMenu activity
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Don't restart the music when resuming the tutorial activity
        // The music should continue playing from the MainMenu activity
    }
}
