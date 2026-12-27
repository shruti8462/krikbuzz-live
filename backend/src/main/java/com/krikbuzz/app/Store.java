package com.krikbuzz.app;

import com.krikbuzz.core.Ball;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** All SQL lives here. */
@Repository
public class Store {
    public record User(long id, String email, String name, String passwordHash, String role) {
        public Map<String, Object> toJson() {
            return Map.of("id", id, "email", email, "name", name, "role", role);
        }
    }

    private static final RowMapper<User> USER = (r, i) -> new User(r.getLong("id"), r.getString("email"),
            r.getString("name"), r.getString("password_hash"), r.getString("role"));

    private static final RowMapper<Ball> BALL = (r, i) -> new Ball(r.getString("match_id"), r.getLong("seq"),
            r.getInt("game"), r.getInt("innings"), r.getInt("over_no"), r.getInt("ball_no"),
            r.getString("batting_team"), r.getString("batter"), r.getString("bowler"), r.getInt("bat_runs"),
            r.getInt("extra_runs"), r.getString("extra_type"), r.getBoolean("wicket"), r.getInt("score"),
            r.getInt("wickets"), r.getInt("legal_balls"), r.getInt("target"), r.getInt("striker_idx"),
            r.getInt("non_striker_idx"), r.getString("commentary"));

    private final JdbcTemplate db;

    public Store(JdbcTemplate db) { this.db = db; }

    public void createUser(String email, String name, String hash, String role) {
        db.update("INSERT INTO users (email, name, password_hash, role) VALUES (?,?,?,?)", email, name, hash, role);
    }

    public User userByEmail(String email) {
        return db.query("SELECT * FROM users WHERE email=?", USER, email).stream().findFirst().orElse(null);
    }

    public User userById(long id) {
        return db.query("SELECT * FROM users WHERE id=?", USER, id).stream().findFirst().orElse(null);
    }

    public void saveBall(Ball b) {
        db.update("INSERT INTO balls (match_id,seq,game,innings,over_no,ball_no,batting_team,batter,bowler,bat_runs,"
                        + "extra_runs,extra_type,wicket,score,wickets,legal_balls,target,striker_idx,non_striker_idx,"
                        + "commentary) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                b.matchId(), b.seq(), b.game(), b.innings(), b.over(), b.ball(), b.battingTeam(), b.batter(),
                b.bowler(), b.batRuns(), b.extraRuns(), b.extraType(), b.wicket(), b.score(), b.wickets(),
                b.legalBalls(), b.target(), b.strikerIdx(), b.nonStrikerIdx(), b.commentary());
    }

    public Ball lastBall(String matchId) {
        return db.query("SELECT * FROM balls WHERE match_id=? ORDER BY seq DESC LIMIT 1", BALL, matchId)
                .stream().findFirst().orElse(null);
    }

    public List<Ball> ballsSince(String matchId, long since) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND seq>? ORDER BY seq", BALL, matchId, since);
    }

    public List<Ball> gameBalls(String matchId, int game) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND game=? ORDER BY seq", BALL, matchId, game);
    }

    public void setCommentary(String matchId, long seq, String text) {
        db.update("UPDATE balls SET commentary=? WHERE match_id=? AND seq=?", text, matchId, seq);
    }

    /** Keeps the last five games so a looping demo does not fill the database. */
    public void prune(String matchId, int currentGame) {
        db.update("DELETE FROM balls WHERE match_id=? AND game<?", matchId, currentGame - 4);
    }

    public void addPrediction(String matchId, int game, int innings, int over, long userId, String bucket) {
        db.update("INSERT INTO predictions (match_id,game,innings,over_no,user_id,bucket) VALUES (?,?,?,?,?,?)",
                matchId, game, innings, over, userId, bucket);
    }

    public void scoreOver(String matchId, int game, int innings, int over, String bucket, int points) {
        db.update("UPDATE predictions SET points=? WHERE match_id=? AND game=? AND innings=? AND over_no=? "
                + "AND bucket=? AND points IS NULL", points, matchId, game, innings, over, bucket);
    }

    public List<Map<String, Object>> leaderboard(String matchId) {
        return db.query("SELECT u.id, u.name, COALESCE(SUM(p.points),0) AS pts, COUNT(*) AS n FROM predictions p "
                        + "JOIN users u ON u.id=p.user_id WHERE p.match_id=? GROUP BY u.id, u.name "
                        + "ORDER BY pts DESC, u.name LIMIT 50",
                (r, i) -> Map.<String, Object>of("userId", r.getLong("id"), "name", r.getString("name"),
                        "points", r.getInt("pts"), "predictions", r.getInt("n")), matchId);
    }

    public void addChat(String matchId, long userId, String name, String text, long at) {
        db.update("INSERT INTO chat (match_id,user_id,name,body,created_at) VALUES (?,?,?,?,?)",
                matchId, userId, name, text, at);
    }

    public List<Map<String, Object>> recentChat(String matchId) {
        return db.query("SELECT * FROM (SELECT * FROM chat WHERE match_id=? ORDER BY id DESC LIMIT 50) t ORDER BY id",
                (r, i) -> Map.<String, Object>of("type", "chat", "name", r.getString("name"),
                        "text", r.getString("body"), "at", r.getLong("created_at")), matchId);
    }

    public void saveSummary(String matchId, int game, int innings, String body) {
        db.update("INSERT INTO summaries (match_id,game,innings,body) VALUES (?,?,?,?)", matchId, game, innings, body);
    }

    public List<Map<String, Object>> summaries(String matchId, int game) {
        return db.query("SELECT * FROM summaries WHERE match_id=? AND game=? ORDER BY innings",
                (r, i) -> Map.<String, Object>of("innings", r.getInt("innings"), "text", r.getString("body")),
                matchId, game);
    }
}
