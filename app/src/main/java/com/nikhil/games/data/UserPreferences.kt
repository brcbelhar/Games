package com.nikhil.games.data

import android.content.Context
import android.content.SharedPreferences

class UserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("arcade_user_prefs", Context.MODE_PRIVATE)

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_USER_NAME, value.trim()).apply()
        }

    val isNameSaved: Boolean
        get() = userName.isNotBlank()

    var snakeHighScore: Int
        get() = prefs.getInt(KEY_SNAKE_HIGH_SCORE, 0)
        set(value) {
            if (value > snakeHighScore) {
                prefs.edit().putInt(KEY_SNAKE_HIGH_SCORE, value).apply()
            }
        }

    var tetrusHighScore: Int
        get() = prefs.getInt(KEY_TETRUS_HIGH_SCORE, 0)
        set(value) {
            if (value > tetrusHighScore) {
                prefs.edit().putInt(KEY_TETRUS_HIGH_SCORE, value).apply()
            }
        }

    var breakoutHighScore: Int
        get() = prefs.getInt(KEY_BREAKOUT_HIGH_SCORE, 0)
        set(value) {
            if (value > breakoutHighScore) {
                prefs.edit().putInt(KEY_BREAKOUT_HIGH_SCORE, value).apply()
            }
        }

    var spaceDodgeHighScore: Int
        get() = prefs.getInt(KEY_SPACE_DODGE_HIGH_SCORE, 0)
        set(value) {
            if (value > spaceDodgeHighScore) {
                prefs.edit().putInt(KEY_SPACE_DODGE_HIGH_SCORE, value).apply()
            }
        }

    var minesweeperHighScore: Int
        get() = prefs.getInt(KEY_MINESWEEPER_HIGH_SCORE, 0)
        set(value) {
            if (value > minesweeperHighScore) {
                prefs.edit().putInt(KEY_MINESWEEPER_HIGH_SCORE, value).apply()
            }
        }

    var sudokuHighScore: Int
        get() = prefs.getInt(KEY_SUDOKU_HIGH_SCORE, 0)
        set(value) {
            if (value > sudokuHighScore) {
                prefs.edit().putInt(KEY_SUDOKU_HIGH_SCORE, value).apply()
            }
        }

    var isSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        }

    var lastAppScreenName: String
        get() = prefs.getString(KEY_LAST_APP_SCREEN, "HOME") ?: "HOME"
        set(value) {
            prefs.edit().putString(KEY_LAST_APP_SCREEN, value).apply()
        }

    fun clearName() {
        prefs.edit().remove(KEY_USER_NAME).apply()
    }

    companion object {
        private const val KEY_USER_NAME = "key_user_name"
        private const val KEY_SNAKE_HIGH_SCORE = "key_snake_high_score"
        private const val KEY_TETRUS_HIGH_SCORE = "key_tetrus_high_score"
        private const val KEY_BREAKOUT_HIGH_SCORE = "key_breakout_high_score"
        private const val KEY_SPACE_DODGE_HIGH_SCORE = "key_space_dodge_high_score"
        private const val KEY_MINESWEEPER_HIGH_SCORE = "key_minesweeper_high_score"
        private const val KEY_SUDOKU_HIGH_SCORE = "key_sudoku_high_score"
        private const val KEY_SOUND_ENABLED = "key_sound_enabled"
        private const val KEY_LAST_APP_SCREEN = "key_last_app_screen"
    }
}
