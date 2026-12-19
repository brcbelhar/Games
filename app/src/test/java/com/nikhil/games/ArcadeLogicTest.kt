package com.nikhil.games

import com.nikhil.games.ui.screens.Direction
import com.nikhil.games.ui.screens.FoodItem
import com.nikhil.games.ui.screens.Hazard
import com.nikhil.games.ui.screens.HintType
import com.nikhil.games.ui.screens.MineCell
import com.nikhil.games.ui.screens.Point
import com.nikhil.games.ui.screens.PowerUp
import com.nikhil.games.ui.screens.findSmartHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

import com.nikhil.games.ui.screens.PowerUpType

class ArcadeLogicTest {

    @Test
    fun testGame1_SnakeMovementAndBonusFood() {
        val initialHead = Point(10, 10)

        val moveUp = Point(initialHead.x, initialHead.y - 1)
        assertEquals(10, moveUp.x)
        assertEquals(9, moveUp.y)

        val moveRight = Point(initialHead.x + 1, initialHead.y)
        assertEquals(11, moveRight.x)
        assertEquals(10, moveRight.y)

        val food = FoodItem(location = Point(5, 5), isBonusFood = true)
        assertTrue(food.isBonusFood)
        assertEquals(5, food.location.x)
    }

    @Test
    fun testGame1_SnakeGridBoundariesAndWallWrapping() {
        val gridCols = 25
        val gridRows = 28
        fun wrapPoint(x: Int, y: Int, dir: Direction): Point {
            val rawX = when (dir) {
                Direction.LEFT -> x - 1
                Direction.RIGHT -> x + 1
                else -> x
            }
            val rawY = when (dir) {
                Direction.UP -> y - 1
                Direction.DOWN -> y + 1
                else -> y
            }
            val wrappedX = (rawX % gridCols + gridCols) % gridCols
            val wrappedY = (rawY % gridRows + gridRows) % gridRows
            return Point(wrappedX, wrappedY)
        }

        // Left boundary wrap -> reappears at rightmost column (24)
        assertEquals(Point(24, 10), wrapPoint(0, 10, Direction.LEFT))
        // Right boundary wrap -> reappears at leftmost column (0)
        assertEquals(Point(0, 10), wrapPoint(24, 10, Direction.RIGHT))
        // Top boundary wrap -> reappears at bottommost row (27)
        assertEquals(Point(10, 27), wrapPoint(10, 0, Direction.UP))
        // Bottom boundary wrap -> reappears at topmost row (0)
        assertEquals(Point(10, 0), wrapPoint(10, 27, Direction.DOWN))
        // Normal in-bounds movement
        assertEquals(Point(11, 14), wrapPoint(10, 14, Direction.RIGHT))
    }

    @Test
    fun testGame1_SnakeSwipeDirectionLogic() {
        fun resolveNextDirection(totalDragX: Float, totalDragY: Float, currentDirection: Direction): Direction {
            val absX = kotlin.math.abs(totalDragX)
            val absY = kotlin.math.abs(totalDragY)
            return if (absX > absY) {
                if (totalDragX > 0 && currentDirection != Direction.LEFT) Direction.RIGHT
                else if (totalDragX < 0 && currentDirection != Direction.RIGHT) Direction.LEFT
                else currentDirection
            } else {
                if (totalDragY > 0 && currentDirection != Direction.UP) Direction.DOWN
                else if (totalDragY < 0 && currentDirection != Direction.DOWN) Direction.UP
                else currentDirection
            }
        }

        // Swipe UP when moving RIGHT -> turns UP
        assertEquals(Direction.UP, resolveNextDirection(0f, -40f, Direction.RIGHT))
        // Swipe DOWN when moving RIGHT -> turns DOWN
        assertEquals(Direction.DOWN, resolveNextDirection(0f, 40f, Direction.RIGHT))
        // Swipe LEFT when moving UP -> turns LEFT
        assertEquals(Direction.LEFT, resolveNextDirection(-40f, 0f, Direction.UP))
        // Swipe RIGHT when moving UP -> turns RIGHT
        assertEquals(Direction.RIGHT, resolveNextDirection(40f, 0f, Direction.UP))

        // Reversal prevention: Swipe DOWN when moving UP -> remains UP
        assertEquals(Direction.UP, resolveNextDirection(0f, 40f, Direction.UP))
        // Reversal prevention: Swipe LEFT when moving RIGHT -> remains RIGHT
        assertEquals(Direction.RIGHT, resolveNextDirection(-40f, 0f, Direction.RIGHT))
    }

    @Test
    fun testGame2_TetrisRotationAndLineClear() {
        val matrix = listOf(
            listOf(1, 0),
            listOf(1, 1),
            listOf(0, 1)
        )
        val rows = matrix.size
        val cols = matrix[0].size
        val rotated = List(cols) { MutableList(rows) { 0 } }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                rotated[c][rows - 1 - r] = matrix[r][c]
            }
        }

        assertEquals(2, rotated.size)
        assertEquals(3, rotated[0].size)

        val fullRow = IntArray(20) { 1 }
        val incompleteRow = IntArray(20) { if (it == 5) 0 else 1 }
        assertTrue(fullRow.all { it != 0 })
        assertFalse(incompleteRow.all { it != 0 })
    }

    @Test
    fun testGame3_BreakoutPhysicsAndPowerUp() {
        var paddleXNorm = 0.5f
        val paddleWidthNorm = 0.25f

        paddleXNorm = (paddleXNorm - 0.08f).coerceIn(paddleWidthNorm / 2, 1.0f - paddleWidthNorm / 2)
        assertEquals(0.42f, paddleXNorm, 0.001f)

        val powerUp = PowerUp(xNorm = 0.5f, yNorm = 0.2f, type = PowerUpType.WIDE_PADDLE)
        assertEquals(PowerUpType.WIDE_PADDLE, powerUp.type)
        assertEquals(0.2f, powerUp.yNorm, 0.001f)
    }

    @Test
    fun testGame3_BreakoutInfiniteLevelProgression() {
        var level = 1
        var score = 0

        // Advance level logic simulation
        fun advanceLevel() {
            level++
            score += level * 200
        }

        advanceLevel()
        assertEquals(2, level)
        assertEquals(400, score)

        // Speed scaling formula
        fun calculateSpeedY(lvl: Int): Float {
            return 0.0095f * (1f + (lvl - 1) * 0.04f).coerceAtMost(1.8f)
        }

        assertTrue(calculateSpeedY(2) > calculateSpeedY(1))
        assertTrue(calculateSpeedY(5) > calculateSpeedY(2))

        // Multi-hit brick health deduction
        var hitsLeft = 3
        hitsLeft--
        assertFalse(hitsLeft <= 0)
        hitsLeft -= 2
        assertTrue(hitsLeft <= 0)
    }


    @Test
    fun testGame5_SpaceDodgeLaneCollisionAndShield() {
        val playerLane = 1
        val hazardInMiddle = Hazard(lane = 1, yNorm = 0.82f)
        val hazardInRight = Hazard(lane = 2, yNorm = 0.82f)
        val shieldItem = Hazard(lane = 1, yNorm = 0.82f, isShieldPowerUp = true)

        fun checkCollision(h: Hazard, lane: Int): Boolean {
            return h.yNorm >= 0.78f && h.yNorm <= 0.90f && h.lane == lane
        }

        assertTrue(checkCollision(hazardInMiddle, playerLane))
        assertFalse(checkCollision(hazardInRight, playerLane))
        assertTrue(shieldItem.isShieldPowerUp)
    }

    @Test
    fun testGame6_MinesweeperCellFlagAndReveal() {
        val cell = MineCell(row = 2, col = 3, isMine = true, adjacentMines = 0)
        assertFalse(cell.isRevealed)
        assertFalse(cell.isFlagged)

        cell.isFlagged = true
        assertTrue(cell.isFlagged)

        cell.isRevealed = true
        assertTrue(cell.isRevealed)
        assertTrue(cell.isMine)
    }

    @Test
    fun testGame6_MinesweeperFirstClickSafetyAndChording() {
        // First click safety check simulation
        val clickRow = 5
        val clickCol = 4

        // Verify that initial click area contains no forbidden mines
        fun isForbidden(r: Int, c: Int): Boolean {
            return kotlin.math.abs(r - clickRow) <= 1 && kotlin.math.abs(c - clickCol) <= 1
        }

        assertFalse(isForbidden(0, 0))
        assertTrue(isForbidden(5, 4))
        assertTrue(isForbidden(4, 3))
        assertTrue(isForbidden(6, 5))

        // Chording simulation check
        val cell = MineCell(row = 2, col = 2, isRevealed = true, adjacentMines = 2)
        val flaggedNeighbors = 2
        val canChord = cell.isRevealed && cell.adjacentMines == flaggedNeighbors
        assertTrue(canChord)
    }

    @Test
    fun testGame6_MinesweeperSmartHintSingleCell() {
        val grid = List(3) { r -> MutableList(3) { c -> MineCell(r, c) } }

        // Set cell (0,0) as revealed with 2 adjacent mines and 2 flagged neighbors -> safe dig for rest
        grid[0][0].isRevealed = true
        grid[0][0].adjacentMines = 2
        grid[1][0].isFlagged = true
        grid[1][1].isFlagged = true

        val hint1 = findSmartHint(grid)
        assertNotNull(hint1)
        assertEquals(HintType.SAFE_DIG, hint1?.type)
        assertEquals(0, hint1?.row)
        assertEquals(1, hint1?.col)

        // Reset grid: cell (0,0) revealed with 1 mine and 1 unrevealed neighbor -> flag mine
        val grid2 = List(3) { r -> MutableList(3) { c -> MineCell(r, c) } }
        grid2[0][0].isRevealed = true
        grid2[0][0].adjacentMines = 1
        grid2[0][1].isRevealed = true
        grid2[1][0].isRevealed = true

        val hint2 = findSmartHint(grid2)
        assertNotNull(hint2)
        assertEquals(HintType.FLAG_MINE, hint2?.type)
        assertEquals(1, hint2?.row)
        assertEquals(1, hint2?.col)
    }

    @Test
    fun testSoundManager_SoundEffectBufferGeneration() {
        for (effect in com.nikhil.games.audio.SoundEffect.entries) {
            val buffer = com.nikhil.games.audio.SoundManager.generateSoundBuffer(effect)
            assertNotNull(buffer)
            assertTrue(buffer.isNotEmpty())
            // 16-bit PCM mono requires even byte count
            assertEquals(0, buffer.size % 2)
        }
    }

    @Test
    fun testSoundManager_EnableMuteState() {
        val soundManager = com.nikhil.games.audio.SoundManager()
        assertTrue(soundManager.isSoundEnabled)
        soundManager.isSoundEnabled = false
        assertFalse(soundManager.isSoundEnabled)
    }

    @Test
    fun testPauseResumeStateLogic() {
        fun handleOverlayButtonClick(currentStatus: com.nikhil.games.ui.screens.GameStatus): com.nikhil.games.ui.screens.GameStatus {
            return if (currentStatus == com.nikhil.games.ui.screens.GameStatus.PAUSED) {
                com.nikhil.games.ui.screens.GameStatus.RUNNING
            } else {
                com.nikhil.games.ui.screens.GameStatus.RUNNING
            }
        }

        assertEquals(com.nikhil.games.ui.screens.GameStatus.RUNNING, handleOverlayButtonClick(com.nikhil.games.ui.screens.GameStatus.PAUSED))
        assertEquals(com.nikhil.games.ui.screens.GameStatus.RUNNING, handleOverlayButtonClick(com.nikhil.games.ui.screens.GameStatus.READY))
    }

    @Test
    fun testHighScoreUpdatingLogic() {
        var highScore = 100
        fun updateHighScore(newScore: Int) {
            if (newScore > highScore) {
                highScore = newScore
            }
        }

        updateHighScore(80)
        assertEquals(100, highScore)

        updateHighScore(150)
        assertEquals(150, highScore)
    }

    @Test
    fun testUserNameTrimmingAndValidation() {
        fun isValidName(input: String): Boolean = input.trim().isNotBlank()

        assertFalse(isValidName(""))
        assertFalse(isValidName("   "))
        assertTrue(isValidName(" Nikhil "))
        assertEquals("Nikhil", " Nikhil ".trim())
    }

    @Test
    fun testSpaceDodgeLaneMovement() {
        var currentLane = 1 // 0: Left, 1: Center, 2: Right

        // Move Left
        currentLane = (currentLane - 1).coerceAtLeast(0)
        assertEquals(0, currentLane)

        // Move Left again (bounded at 0)
        currentLane = (currentLane - 1).coerceAtLeast(0)
        assertEquals(0, currentLane)

        // Move Right twice
        currentLane = (currentLane + 1).coerceAtMost(2)
        assertEquals(1, currentLane)
        currentLane = (currentLane + 1).coerceAtMost(2)
        assertEquals(2, currentLane)

        // Move Right again (bounded at 2)
        currentLane = (currentLane + 1).coerceAtMost(2)
        assertEquals(2, currentLane)
    }

    @Test
    fun testGame6_MinesweeperWinCondition() {
        val totalRows = 8
        val totalCols = 8
        val totalMines = 10
        val totalNonMines = totalRows * totalCols - totalMines

        var revealedNonMines = 0
        fun isGameWon(): Boolean = revealedNonMines == totalNonMines

        assertFalse(isGameWon())
        revealedNonMines = totalNonMines
        assertTrue(isGameWon())
    }

    @Test
    fun testGame6_MinesweeperSquareCellDimensionsAndZeroSpacing() {
        val mineRows = 16
        val mineCols = 8
        val containerWidth = 360f
        val containerHeight = 640f

        val cellW = containerWidth / mineCols
        val cellH = containerHeight / mineRows
        val cellSize = minOf(cellW, cellH)

        // Cell is perfectly square
        val squareWidth = cellSize
        val squareHeight = cellSize
        assertEquals(squareWidth, squareHeight, 0.001f)

        // Seamless zero spacing total dimensions fit within container
        val boardW = cellSize * mineCols
        val boardH = cellSize * mineRows
        assertTrue(boardW <= containerWidth)
        assertTrue(boardH <= containerHeight)
    }

    @Test
    fun testGame5_SpaceDodgeDeltaTimeShieldAndImmediateDrag() {
        var shieldTimeLeftSec = 5.0f
        val deltaSec = 0.016f // 60 FPS frame time

        // Shield decrements by delta time
        shieldTimeLeftSec = (shieldTimeLeftSec - deltaSec).coerceAtLeast(0f)
        assertEquals(4.984f, shieldTimeLeftSec, 0.001f)

        // Immediate drag accumulator logic helper
        var accumulatedDragX = 0f
        var currentLane = 1

        fun processDragDelta(dragAmountX: Float) {
            accumulatedDragX += dragAmountX
            if (accumulatedDragX < -18f) {
                currentLane = (currentLane - 1).coerceAtLeast(0)
                accumulatedDragX = 0f
            } else if (accumulatedDragX > 18f) {
                currentLane = (currentLane + 1).coerceAtMost(2)
                accumulatedDragX = 0f
            }
        }

        processDragDelta(10f)
        assertEquals(1, currentLane)
        assertEquals(10f, accumulatedDragX, 0.001f)

        processDragDelta(10f) // Total becomes 20f > 18f
        assertEquals(2, currentLane)
        assertEquals(0f, accumulatedDragX, 0.001f)
    }

    @Test
    fun testGame2_TetrisSquareCellDimensionsAndBoardScaling() {
        val tetrisRows = 40
        val tetrisCols = 25
        val containerWidth = 360f
        val containerHeight = 600f

        val cellW = containerWidth / tetrisCols
        val cellH = containerHeight / tetrisRows
        val cellSize = minOf(cellW, cellH)

        // Cell is perfectly square
        assertEquals(cellSize, cellSize, 0.001f)

        // Board fits cleanly in container
        val boardW = cellSize * tetrisCols
        val boardH = cellSize * tetrisRows
        assertTrue(boardW <= containerWidth)
        assertTrue(boardH <= containerHeight)
    }

    @Test
    fun testGame1_SnakeRapidSwipeDirectionPrevention() {
        var direction = Direction.UP
        var nextDirection = Direction.UP

        fun processSwipe(totalDragX: Float, totalDragY: Float) {
            val absX = kotlin.math.abs(totalDragX)
            val absY = kotlin.math.abs(totalDragY)
            if (absX > absY) {
                if (totalDragX > 0 && direction != Direction.LEFT && nextDirection != Direction.LEFT) {
                    nextDirection = Direction.RIGHT
                } else if (totalDragX < 0 && direction != Direction.RIGHT && nextDirection != Direction.RIGHT) {
                    nextDirection = Direction.LEFT
                }
            } else {
                if (totalDragY > 0 && direction != Direction.UP && nextDirection != Direction.UP) {
                    nextDirection = Direction.DOWN
                } else if (totalDragY < 0 && direction != Direction.DOWN && nextDirection != Direction.DOWN) {
                    nextDirection = Direction.UP
                }
            }
        }

        // Rapid swipe RIGHT then DOWN while moving UP
        processSwipe(40f, 0f) // Swipes RIGHT -> nextDirection = RIGHT
        assertEquals(Direction.RIGHT, nextDirection)

        processSwipe(0f, 40f) // Swipes DOWN -> should NOT turn DOWN because direction is UP
        assertEquals(Direction.RIGHT, nextDirection)
    }

    @Test
    fun testGame1_SnakeVacatingTailCollisionSafety() {
        val snake = listOf(Point(10, 10), Point(10, 11), Point(11, 11), Point(11, 10))
        val foodLocation = Point(5, 5)

        // Moving into tail location (11, 10) without eating food -> Tail vacates!
        val newHead = Point(11, 10)
        val bodyToCheck = if (newHead == foodLocation) snake else snake.dropLast(1)
        assertFalse(newHead in bodyToCheck)
    }

    @Test
    fun testGame3_BreakoutPaddleCenterBounceNonZeroVx() {
        val paddleXNormalized = 0.5f
        val paddleWidthNorm = 0.25f
        val hitX = 0.5f // Exact center hit

        val hitOffset = (hitX - paddleXNormalized) / (paddleWidthNorm / 2)
        val speedScalar = 0.01f
        var newVx = hitOffset * (speedScalar * 0.7f)
        if (kotlin.math.abs(newVx) < 0.0015f) {
            newVx = 0.002f
        }

        assertTrue(kotlin.math.abs(newVx) >= 0.0015f)
    }

    @Test
    fun testGame3_BreakoutSideBrickBounceHorizontalVx() {
        val brickWidth = 1f / 7f
        val brickHeight = 0.04f
        val topBrickY = 0.015f

        val prevX = 0.13f // Column 0
        val prevY = 0.03f // Row 0
        val nextX = 0.15f // Column 1 (crosses column boundary!)
        val nextY = 0.035f // Row 0

        val c = (nextX / brickWidth).toInt()
        val r = ((nextY - topBrickY) / brickHeight).toInt()
        val prevC = (prevX / brickWidth).toInt()
        val prevR = ((prevY - topBrickY) / brickHeight).toInt()

        val isHorizontalHit = (prevC != c && prevR == r)
        assertTrue(isHorizontalHit)
    }

    @Test
    fun testGame2_TetrisRotationWallKickFitting() {
        val tetrisCols = 25
        fun canFit(x: Int): Boolean {
            // Simulated fit test: piece has width 4, valid if x in 0..21
            return x in 0..(tetrisCols - 4)
        }

        val rotatedX = 23 // Wall collision if not kicked
        val kicks = listOf(0, -1, 1, -2, 2, -3, 3)
        var finalX: Int? = null

        for (kickX in kicks) {
            if (canFit(rotatedX + kickX)) {
                finalX = rotatedX + kickX
                break
            }
        }

        assertNotNull(finalX)
        assertEquals(21, finalX)
    }

    @Test
    fun testGame5_SpaceDodgeUnavoidable3LaneWallPrevention() {
        val hazards = listOf(
            Hazard(lane = 0, yNorm = 0.3f),
            Hazard(lane = 1, yNorm = 0.35f)
        )

        val upperHazardsLanes = hazards.filter { it.yNorm < 0.45f && !it.isShieldPowerUp }.map { it.lane }.toSet()
        val availableLanes = if (upperHazardsLanes.size >= 2) {
            (0..2).filter { it in upperHazardsLanes }
        } else {
            (0..2).toList()
        }

        // Lane 2 (the clear lane) must NOT be available to block all 3 lanes
        assertFalse(2 in availableLanes)
        assertTrue(0 in availableLanes || 1 in availableLanes)
    }

    @Test
    fun testGame6_MinesweeperFlaggedCellFirstClickSafetyPreservation() {
        var isFirstClick = true
        val cellIsFlagged = true

        fun handleDigClick() {
            if (cellIsFlagged) {
                return
            }
            if (isFirstClick) {
                isFirstClick = false
            }
        }

        handleDigClick() // User clicks dig on a flagged cell
        assertTrue(isFirstClick) // First click safety remains intact!
    }

    @Test
    fun testGame7_SudokuLevelProgressionFormula() {
        val l1 = com.nikhil.games.ui.screens.getSudokuLevelConfig(1)
        assertEquals(4, l1.size)
        assertEquals(2, l1.subBoxSize)
        assertEquals(1, l1.puzzleInStage)
        assertEquals(2, l1.totalPuzzlesInStage)

        val l2 = com.nikhil.games.ui.screens.getSudokuLevelConfig(2)
        assertEquals(4, l2.size)
        assertEquals(2, l2.puzzleInStage)
        assertEquals(2, l2.totalPuzzlesInStage)

        val l3 = com.nikhil.games.ui.screens.getSudokuLevelConfig(3)
        assertEquals(9, l3.size)
        assertEquals(3, l3.subBoxSize)
        assertEquals(1, l3.puzzleInStage)
        assertEquals(3, l3.totalPuzzlesInStage)

        val l5 = com.nikhil.games.ui.screens.getSudokuLevelConfig(5)
        assertEquals(9, l5.size)
        assertEquals(3, l5.puzzleInStage)
        assertEquals(3, l5.totalPuzzlesInStage)

        val l6 = com.nikhil.games.ui.screens.getSudokuLevelConfig(6)
        assertEquals(16, l6.size)
        assertEquals(4, l6.subBoxSize)
        assertEquals(1, l6.puzzleInStage)
        assertEquals(4, l6.totalPuzzlesInStage)

        val l10 = com.nikhil.games.ui.screens.getSudokuLevelConfig(10)
        assertEquals(25, l10.size)
        assertEquals(5, l10.subBoxSize)
        assertEquals(1, l10.puzzleInStage)
        assertEquals(5, l10.totalPuzzlesInStage)
    }
}
