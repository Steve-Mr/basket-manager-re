package top.maary.basketmanager.re.data.local.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import top.maary.basketmanager.re.data.local.entity.*

class BasketManagerDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "basket_manager_re.db"
        const val DATABASE_VERSION = 3

        const val TABLE_GAME_SESSION = "game_session"
        const val TABLE_TEAM = "team"
        const val TABLE_PLAYER = "player"
        const val TABLE_TACTIC = "tactic"
        const val TABLE_MATCH = "matches"
        const val TABLE_MATCH_RESULT = "match_result"
        const val TABLE_STANDINGS = "standings"
        const val TABLE_PLAYOFF_SERIES = "playoff_series"
        const val TABLE_NEWS = "news"
        const val TABLE_DRAFT_PICK = "draft_pick"
        const val TABLE_CHALLENGE = "challenge"
        const val TABLE_PENDING_OFFER = "pending_offer"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE $TABLE_GAME_SESSION (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                currentSeason INTEGER NOT NULL DEFAULT 1,
                currentMatchday INTEGER NOT NULL DEFAULT 1,
                userTeamId INTEGER NOT NULL DEFAULT 0,
                autoLineupEnabled INTEGER NOT NULL DEFAULT 1,
                createdAt INTEGER NOT NULL,
                lastPlayedAt INTEGER NOT NULL
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_TEAM (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                name TEXT NOT NULL,
                fullName TEXT NOT NULL,
                conference INTEGER NOT NULL,
                division INTEGER NOT NULL,
                salaryCap INTEGER NOT NULL,
                colorHex TEXT NOT NULL
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_PLAYER (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                teamId INTEGER,
                name TEXT NOT NULL,
                age INTEGER NOT NULL,
                potential INTEGER NOT NULL,
                yearsContract INTEGER NOT NULL,
                salary INTEGER NOT NULL,
                loyalty INTEGER NOT NULL DEFAULT 3,
                yearsExperience INTEGER NOT NULL DEFAULT 0,
                positionFirst INTEGER NOT NULL,
                positionSecond INTEGER NOT NULL DEFAULT 0,
                skillPhysique INTEGER NOT NULL,
                skillBlock INTEGER NOT NULL,
                skillSteal INTEGER NOT NULL,
                skillRebound INTEGER NOT NULL,
                skillPass INTEGER NOT NULL,
                skillShotInterior INTEGER NOT NULL,
                skillShotExterior INTEGER NOT NULL,
                skillShotFree INTEGER NOT NULL,
                stateEnergy INTEGER NOT NULL DEFAULT 99,
                stateForm INTEGER NOT NULL DEFAULT 50,
                stateInjury INTEGER NOT NULL DEFAULT 0,
                playerStatus TEXT NOT NULL DEFAULT 'ACTIVE',
                draftClassSeason INTEGER
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_TACTIC (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                teamId INTEGER NOT NULL,
                gameType INTEGER NOT NULL DEFAULT 0,
                benchImportance INTEGER NOT NULL DEFAULT 3,
                shotInteriorPercent INTEGER NOT NULL DEFAULT 40,
                shotTriplePercent INTEGER NOT NULL DEFAULT 40,
                starterPgId INTEGER,
                starterSgId INTEGER,
                starterSfId INTEGER,
                starterPfId INTEGER,
                starterCId INTEGER,
                reservePgId INTEGER,
                reserveSgId INTEGER,
                reserveSfId INTEGER,
                reservePfId INTEGER,
                reserveCId INTEGER,
                starOnePlayerId INTEGER,
                starTwoPlayerId INTEGER,
                starThreePlayerId INTEGER
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_MATCH (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                matchday INTEGER NOT NULL,
                teamLocalId INTEGER NOT NULL,
                teamVisitorId INTEGER NOT NULL,
                name TEXT,
                localScore INTEGER,
                visitorScore INTEGER,
                localQuarter1 INTEGER,
                localQuarter2 INTEGER,
                localQuarter3 INTEGER,
                localQuarter4 INTEGER,
                localOt INTEGER,
                visitorQuarter1 INTEGER,
                visitorQuarter2 INTEGER,
                visitorQuarter3 INTEGER,
                visitorQuarter4 INTEGER,
                visitorOt INTEGER,
                isPlayed INTEGER NOT NULL DEFAULT 0
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_MATCH_RESULT (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                matchId INTEGER NOT NULL,
                playerId INTEGER NOT NULL,
                playerName TEXT NOT NULL,
                teamId INTEGER NOT NULL,
                matchday INTEGER NOT NULL,
                minutesPlayed INTEGER NOT NULL DEFAULT 0,
                points INTEGER NOT NULL DEFAULT 0,
                fouls INTEGER NOT NULL DEFAULT 0,
                blocks INTEGER NOT NULL DEFAULT 0,
                steals INTEGER NOT NULL DEFAULT 0,
                rebounds INTEGER NOT NULL DEFAULT 0,
                passesOk INTEGER NOT NULL DEFAULT 0,
                passesKo INTEGER NOT NULL DEFAULT 0,
                shotsFreeOk INTEGER NOT NULL DEFAULT 0,
                shotsFreeKo INTEGER NOT NULL DEFAULT 0,
                shotsInteriorOk INTEGER NOT NULL DEFAULT 0,
                shotsInteriorKo INTEGER NOT NULL DEFAULT 0,
                shotsExteriorDoubleOk INTEGER NOT NULL DEFAULT 0,
                shotsExteriorDoubleKo INTEGER NOT NULL DEFAULT 0,
                shotsExteriorTripleOk INTEGER NOT NULL DEFAULT 0,
                shotsExteriorTripleKo INTEGER NOT NULL DEFAULT 0
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_STANDINGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                teamId INTEGER NOT NULL,
                teamName TEXT NOT NULL,
                conference INTEGER NOT NULL,
                division INTEGER NOT NULL,
                gamesWon INTEGER NOT NULL DEFAULT 0,
                gamesLost INTEGER NOT NULL DEFAULT 0,
                pointsScored INTEGER NOT NULL DEFAULT 0,
                pointsAllowed INTEGER NOT NULL DEFAULT 0
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_PLAYOFF_SERIES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                conference INTEGER,
                round INTEGER NOT NULL,
                seed1 INTEGER NOT NULL,
                seed2 INTEGER NOT NULL,
                team1Id INTEGER NOT NULL,
                team2Id INTEGER NOT NULL,
                team1Wins INTEGER NOT NULL DEFAULT 0,
                team2Wins INTEGER NOT NULL DEFAULT 0,
                winnerTeamId INTEGER
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_NEWS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                matchday INTEGER NOT NULL,
                type TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                team1Id INTEGER,
                team2Id INTEGER,
                playerId INTEGER,
                createdAt INTEGER NOT NULL
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_DRAFT_PICK (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                originalTeamId INTEGER NOT NULL,
                currentTeamId INTEGER NOT NULL,
                round INTEGER NOT NULL,
                position INTEGER,
                marketValue REAL NOT NULL DEFAULT 0.0
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_CHALLENGE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                teamName TEXT NOT NULL UNIQUE,
                completed INTEGER NOT NULL DEFAULT 0,
                completedSeason INTEGER
            )
        """)

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_PENDING_OFFER (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                playerId INTEGER NOT NULL,
                teamId INTEGER NOT NULL,
                salary INTEGER NOT NULL,
                years INTEGER NOT NULL,
                isRenewal INTEGER NOT NULL DEFAULT 0,
                createdMatchday INTEGER NOT NULL,
                resolveMatchday INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING'
            )
        """)

        // Create Indices for fast querying
        db.execSQL("CREATE INDEX idx_player_game_team ON $TABLE_PLAYER (gameId, teamId)")
        db.execSQL("CREATE INDEX idx_player_game_status ON $TABLE_PLAYER (gameId, playerStatus, draftClassSeason)")
        db.execSQL("CREATE INDEX idx_match_game_day ON $TABLE_MATCH (gameId, matchday)")
        db.execSQL("CREATE INDEX idx_match_result_game ON $TABLE_MATCH_RESULT (gameId, playerId)")
        db.execSQL("CREATE INDEX idx_news_game_day ON $TABLE_NEWS (gameId, matchday)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_offer_game_status ON $TABLE_PENDING_OFFER (gameId, status, resolveMatchday)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            migrateV1ToV2(db)
        }
        if (oldVersion < 3) {
            migrateV2ToV3(db)
        }
    }

    private fun migrateV2ToV3(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_PENDING_OFFER (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                gameId INTEGER NOT NULL,
                playerId INTEGER NOT NULL,
                teamId INTEGER NOT NULL,
                salary INTEGER NOT NULL,
                years INTEGER NOT NULL,
                isRenewal INTEGER NOT NULL DEFAULT 0,
                createdMatchday INTEGER NOT NULL,
                resolveMatchday INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING'
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_offer_game_status ON $TABLE_PENDING_OFFER (gameId, status, resolveMatchday)")
    }

    private fun migrateV1ToV2(db: SQLiteDatabase) {
        val existingCols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($TABLE_PLAYER)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(c.getString(nameIdx))
            }
        }
        if ("playerStatus" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_PLAYER ADD COLUMN playerStatus TEXT NOT NULL DEFAULT 'ACTIVE'")
        }
        if ("draftClassSeason" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_PLAYER ADD COLUMN draftClassSeason INTEGER")
        }
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_player_game_status ON $TABLE_PLAYER (gameId, playerStatus, draftClassSeason)")

        // Backfill explicit identities without deleting any existing save data
        db.execSQL("UPDATE $TABLE_PLAYER SET playerStatus = 'ACTIVE', draftClassSeason = NULL WHERE teamId IS NOT NULL AND teamId > 0")
        db.execSQL("UPDATE $TABLE_PLAYER SET playerStatus = 'FREE_AGENT', draftClassSeason = NULL WHERE teamId IS NULL OR teamId = 0")

        val sessions = mutableListOf<Triple<Long, Int, Int>>()
        db.rawQuery("SELECT id, currentSeason, currentMatchday FROM $TABLE_GAME_SESSION", null).use { c ->
            while (c.moveToNext()) {
                sessions.add(Triple(c.getLong(0), c.getInt(1), c.getInt(2)))
            }
        }

        sessions.forEach { (gameId, currentSeason, currentMatchday) ->
            val candidateCount = db.rawQuery(
                "SELECT COUNT(*) FROM $TABLE_PLAYER WHERE gameId = ? AND (teamId IS NULL OR teamId = 0) AND yearsContract = 0 AND yearsExperience = 0 AND age <= 21 AND name != 'Sarid Bhullar'",
                arrayOf(gameId.toString())
            ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

            if (currentMatchday < 233 && candidateCount >= 30) {
                db.execSQL(
                    "UPDATE $TABLE_PLAYER SET playerStatus = 'DRAFT_PROSPECT', draftClassSeason = ? WHERE gameId = ? AND (teamId IS NULL OR teamId = 0) AND yearsContract = 0 AND yearsExperience = 0 AND age <= 21 AND name != 'Sarid Bhullar'",
                    arrayOf(currentSeason, gameId)
                )
            } else if (candidateCount > 0) {
                db.execSQL(
                    "UPDATE $TABLE_PLAYER SET playerStatus = 'UNDRAFTED_FA', draftClassSeason = NULL WHERE gameId = ? AND (teamId IS NULL OR teamId = 0) AND yearsContract = 0 AND yearsExperience = 0 AND age <= 21 AND name != 'Sarid Bhullar'",
                    arrayOf(gameId)
                )
            }
        }
    }
}
