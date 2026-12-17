package com.nikhil.games.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson

data class PointData(val x: Int, val y: Int)

data class SnakeStateData(
    val gridRows: Int,
    val snake: List<PointData>,
    val direction: String,
    val nextDirection: String,
    val foodLocation: PointData,
    val isBonusFood: Boolean,
    val gameSpeedMs: Long,
    val score: Int,
    val status: String
)

data class TetrisStateData(
    val tetrisRows: Int,
    val grid: List<List<Int>>,
    val gridColorsArgb: List<List<Int>>,
    val currentShapeMatrix: List<List<Int>>,
    val currentShapeColorArgb: Int,
    val nextShapeMatrix: List<List<Int>>,
    val nextShapeColorArgb: Int,
    val currentX: Int,
    val currentY: Int,
    val linesCleared: Int,
    val score: Int,
    val status: String
)

data class BrickStateData(
    val row: Int,
    val col: Int,
    val hitsLeft: Int,
    val maxHits: Int,
    val isDestroyed: Boolean,
    val colorArgb: Int
)

data class PowerUpStateData(
    val xNorm: Float,
    val yNorm: Float,
    val type: String
)

data class BreakoutStateData(
    val level: Int,
    val bricks: List<List<BrickStateData>>,
    val paddleWidthNorm: Float,
    val paddleXNormalized: Float,
    val ballXNormalized: Float,
    val ballYNormalized: Float,
    val ballVx: Float,
    val ballVy: Float,
    val powerUps: List<PowerUpStateData>,
    val lives: Int,
    val score: Int,
    val status: String
)

data class HazardStateData(
    val lane: Int,
    val yNorm: Float,
    val isShieldPowerUp: Boolean,
    val type: String,
    val colorArgb: Int
)

data class SpaceDodgeStateData(
    val playerLane: Int,
    val currentShipXNorm: Float,
    val hazards: List<HazardStateData>,
    val shieldTimeLeftSec: Float,
    val elapsedTimeSec: Float,
    val currentSpeedMps: Float,
    val score: Int,
    val status: String
)

data class MineCellStateData(
    val row: Int,
    val col: Int,
    val isMine: Boolean,
    val adjacentMines: Int,
    val isRevealed: Boolean,
    val isFlagged: Boolean,
    val isExplodedMine: Boolean
)

data class MineHintStateData(
    val row: Int,
    val col: Int,
    val type: String,
    val explanation: String
)

data class MinesweeperStateData(
    val level: Int,
    val isFirstClick: Boolean,
    val grid: List<List<MineCellStateData>>,
    val interactionMode: String,
    val hintsLeft: Int,
    val scansLeft: Int,
    val score: Int,
    val status: String,
    val activeHint: MineHintStateData?
)

data class SudokuCellStateData(
    val row: Int,
    val col: Int,
    val value: Int,
    val solutionValue: Int,
    val isGiven: Boolean,
    val isConflict: Boolean
)

data class SudokuStateData(
    val level: Int,
    val grid: List<List<SudokuCellStateData>>,
    val selectedRow: Int?,
    val selectedCol: Int?,
    val hintsLeft: Int,
    val score: Int,
    val status: String
)

class GameStateStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("arcade_game_states", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveSnakeState(state: SnakeStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_SNAKE_STATE, json).apply()
    }

    fun loadSnakeState(): SnakeStateData? {
        val json = prefs.getString(KEY_SNAKE_STATE, null) ?: return null
        return try {
            gson.fromJson(json, SnakeStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearSnakeState() {
        prefs.edit().remove(KEY_SNAKE_STATE).apply()
    }

    fun saveTetrisState(state: TetrisStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_TETRIS_STATE, json).apply()
    }

    fun loadTetrisState(): TetrisStateData? {
        val json = prefs.getString(KEY_TETRIS_STATE, null) ?: return null
        return try {
            gson.fromJson(json, TetrisStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearTetrisState() {
        prefs.edit().remove(KEY_TETRIS_STATE).apply()
    }

    fun saveBreakoutState(state: BreakoutStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_BREAKOUT_STATE, json).apply()
    }

    fun loadBreakoutState(): BreakoutStateData? {
        val json = prefs.getString(KEY_BREAKOUT_STATE, null) ?: return null
        return try {
            gson.fromJson(json, BreakoutStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearBreakoutState() {
        prefs.edit().remove(KEY_BREAKOUT_STATE).apply()
    }

    fun saveSpaceDodgeState(state: SpaceDodgeStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_SPACE_DODGE_STATE, json).apply()
    }

    fun loadSpaceDodgeState(): SpaceDodgeStateData? {
        val json = prefs.getString(KEY_SPACE_DODGE_STATE, null) ?: return null
        return try {
            gson.fromJson(json, SpaceDodgeStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearSpaceDodgeState() {
        prefs.edit().remove(KEY_SPACE_DODGE_STATE).apply()
    }

    fun saveMinesweeperState(state: MinesweeperStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_MINESWEEPER_STATE, json).apply()
    }

    fun loadMinesweeperState(): MinesweeperStateData? {
        val json = prefs.getString(KEY_MINESWEEPER_STATE, null) ?: return null
        return try {
            gson.fromJson(json, MinesweeperStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearMinesweeperState() {
        prefs.edit().remove(KEY_MINESWEEPER_STATE).apply()
    }

    fun saveSudokuState(state: SudokuStateData) {
        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        prefs.edit().putString(KEY_SUDOKU_STATE, json).apply()
    }

    fun loadSudokuState(): SudokuStateData? {
        val json = prefs.getString(KEY_SUDOKU_STATE, null) ?: return null
        return try {
            gson.fromJson(json, SudokuStateData::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clearSudokuState() {
        prefs.edit().remove(KEY_SUDOKU_STATE).apply()
    }

    companion object {
        private const val KEY_SNAKE_STATE = "key_snake_state"
        private const val KEY_TETRIS_STATE = "key_tetris_state"
        private const val KEY_BREAKOUT_STATE = "key_breakout_state"
        private const val KEY_SPACE_DODGE_STATE = "key_space_dodge_state"
        private const val KEY_MINESWEEPER_STATE = "key_minesweeper_state"
        private const val KEY_SUDOKU_STATE = "key_sudoku_state"
    }
}
