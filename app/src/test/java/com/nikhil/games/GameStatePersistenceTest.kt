package com.nikhil.games

import com.google.gson.Gson
import com.nikhil.games.data.BreakoutStateData
import com.nikhil.games.data.BrickStateData
import com.nikhil.games.data.HazardStateData
import com.nikhil.games.data.MineCellStateData
import com.nikhil.games.data.MineHintStateData
import com.nikhil.games.data.MinesweeperStateData
import com.nikhil.games.data.PointData
import com.nikhil.games.data.PowerUpStateData
import com.nikhil.games.data.SnakeStateData
import com.nikhil.games.data.SpaceDodgeStateData
import com.nikhil.games.data.SudokuCellStateData
import com.nikhil.games.data.SudokuStateData
import com.nikhil.games.data.TetrisStateData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStatePersistenceTest {

    private val gson = Gson()

    @Test
    fun testSnakeStateSerializationAndRunningToPausedMapping() {
        val initialSnake = listOf(PointData(10, 14), PointData(10, 15), PointData(10, 16))
        val state = SnakeStateData(
            gridRows = 28,
            snake = initialSnake,
            direction = "UP",
            nextDirection = "RIGHT",
            foodLocation = PointData(5, 8),
            isBonusFood = true,
            gameSpeedMs = 90L,
            score = 120,
            status = "RUNNING"
        )

        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))

        val loaded = gson.fromJson(json, SnakeStateData::class.java)
        assertNotNull(loaded)
        assertEquals(28, loaded.gridRows)
        assertEquals(3, loaded.snake.size)
        assertEquals(10, loaded.snake[0].x)
        assertEquals(14, loaded.snake[0].y)
        assertEquals("UP", loaded.direction)
        assertEquals("RIGHT", loaded.nextDirection)
        assertEquals(5, loaded.foodLocation.x)
        assertEquals(8, loaded.foodLocation.y)
        assertTrue(loaded.isBonusFood)
        assertEquals(90L, loaded.gameSpeedMs)
        assertEquals(120, loaded.score)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testTetrisStateSerialization() {
        val grid = List(40) { r -> List(25) { c -> if (r == 39) 1 else 0 } }
        val gridColors = List(40) { r -> List(25) { c -> if (r == 39) 0xFF00FF00.toInt() else 0 } }
        val shapeMatrix = listOf(listOf(1, 1, 1, 1))

        val state = TetrisStateData(
            tetrisRows = 40,
            grid = grid,
            gridColorsArgb = gridColors,
            currentShapeMatrix = shapeMatrix,
            currentShapeColorArgb = 0xFFFF0000.toInt(),
            nextShapeMatrix = shapeMatrix,
            nextShapeColorArgb = 0xFF0000FF.toInt(),
            currentX = 10,
            currentY = 15,
            linesCleared = 8,
            score = 800,
            status = "PAUSED"
        )

        val json = gson.toJson(state)
        val loaded = gson.fromJson(json, TetrisStateData::class.java)

        assertNotNull(loaded)
        assertEquals(40, loaded.tetrisRows)
        assertEquals(1, loaded.grid[39][0])
        assertEquals(0, loaded.grid[0][0])
        assertEquals(8, loaded.linesCleared)
        assertEquals(800, loaded.score)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testBreakoutStateSerialization() {
        val brickRow = listOf(BrickStateData(row = 0, col = 0, hitsLeft = 2, maxHits = 2, isDestroyed = false, colorArgb = 0xFFFF0000.toInt()))
        val bricks = listOf(brickRow)
        val powerUps = listOf(PowerUpStateData(xNorm = 0.5f, yNorm = 0.4f, type = "EXTRA_LIFE"))

        val state = BreakoutStateData(
            level = 2,
            bricks = bricks,
            paddleWidthNorm = 0.35f,
            paddleXNormalized = 0.6f,
            ballXNormalized = 0.55f,
            ballYNormalized = 0.70f,
            ballVx = 0.007f,
            ballVy = -0.0095f,
            powerUps = powerUps,
            lives = 4,
            score = 350,
            status = "RUNNING"
        )

        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        val loaded = gson.fromJson(json, BreakoutStateData::class.java)

        assertNotNull(loaded)
        assertEquals(2, loaded.level)
        assertEquals(1, loaded.bricks.size)
        assertEquals(2, loaded.bricks[0][0].hitsLeft)
        assertEquals("EXTRA_LIFE", loaded.powerUps[0].type)
        assertEquals(4, loaded.lives)
        assertEquals(350, loaded.score)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testSpaceDodgeStateSerialization() {
        val hazards = listOf(HazardStateData(lane = 1, yNorm = 0.5f, isShieldPowerUp = false, type = "ASTEROID", colorArgb = 0xFFFF0000.toInt()))
        val state = SpaceDodgeStateData(
            playerLane = 2,
            currentShipXNorm = 0.83f,
            hazards = hazards,
            shieldTimeLeftSec = 3.5f,
            elapsedTimeSec = 24.5f,
            currentSpeedMps = 2.2f,
            score = 240,
            status = "RUNNING"
        )

        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        val loaded = gson.fromJson(json, SpaceDodgeStateData::class.java)

        assertNotNull(loaded)
        assertEquals(2, loaded.playerLane)
        assertEquals(0.83f, loaded.currentShipXNorm, 0.001f)
        assertEquals(1, loaded.hazards.size)
        assertEquals(3.5f, loaded.shieldTimeLeftSec, 0.001f)
        assertEquals(240, loaded.score)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testMinesweeperStateSerialization() {
        val cellRow = listOf(
            MineCellStateData(row = 0, col = 0, isMine = false, adjacentMines = 1, isRevealed = true, isFlagged = false, isExplodedMine = false),
            MineCellStateData(row = 0, col = 1, isMine = true, adjacentMines = 0, isRevealed = false, isFlagged = true, isExplodedMine = false)
        )
        val grid = listOf(cellRow)
        val hint = MineHintStateData(row = 0, col = 1, type = "FLAG_MINE", explanation = "Mine at (0,1)")

        val state = MinesweeperStateData(
            level = 1,
            isFirstClick = false,
            grid = grid,
            interactionMode = "FLAG",
            hintsLeft = 3,
            scansLeft = 2,
            score = 150,
            status = "PAUSED",
            activeHint = hint
        )

        val json = gson.toJson(state)
        val loaded = gson.fromJson(json, MinesweeperStateData::class.java)

        assertNotNull(loaded)
        assertEquals(1, loaded.level)
        assertEquals(false, loaded.isFirstClick)
        assertEquals(true, loaded.grid[0][0].isRevealed)
        assertEquals(true, loaded.grid[0][1].isFlagged)
        assertEquals("FLAG", loaded.interactionMode)
        assertEquals(3, loaded.hintsLeft)
        assertEquals("FLAG_MINE", loaded.activeHint?.type)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testSudokuStateSerialization() {
        val cellRow = listOf(
            SudokuCellStateData(row = 0, col = 0, value = 4, solutionValue = 4, isGiven = true, isConflict = false),
            SudokuCellStateData(row = 0, col = 1, value = 0, solutionValue = 2, isGiven = false, isConflict = false)
        )
        val grid = listOf(cellRow)

        val state = SudokuStateData(
            level = 2,
            grid = grid,
            selectedRow = 0,
            selectedCol = 1,
            hintsLeft = 4,
            score = 300,
            status = "RUNNING"
        )

        val safeStatus = if (state.status == "RUNNING") "PAUSED" else state.status
        val json = gson.toJson(state.copy(status = safeStatus))
        val loaded = gson.fromJson(json, SudokuStateData::class.java)

        assertNotNull(loaded)
        assertEquals(2, loaded.level)
        assertEquals(4, loaded.grid[0][0].value)
        assertEquals(0, loaded.grid[0][1].value)
        assertEquals(0, loaded.selectedRow)
        assertEquals(1, loaded.selectedCol)
        assertEquals("PAUSED", loaded.status)
    }

    @Test
    fun testAppScreenParsingFallback() {
        fun parseScreen(name: String): AppScreen {
            return try {
                AppScreen.valueOf(name)
            } catch (_: Exception) {
                AppScreen.HOME
            }
        }

        assertEquals(AppScreen.SNAKE, parseScreen("SNAKE"))
        assertEquals(AppScreen.TETRUS, parseScreen("TETRUS"))
        assertEquals(AppScreen.BREAKOUT, parseScreen("BREAKOUT"))
        assertEquals(AppScreen.SPACE_DODGE, parseScreen("SPACE_DODGE"))
        assertEquals(AppScreen.MINESWEEPER, parseScreen("MINESWEEPER"))
        assertEquals(AppScreen.SUDOKU, parseScreen("SUDOKU"))
        assertEquals(AppScreen.HOME, parseScreen("INVALID_SCREEN_NAME"))
    }
}
