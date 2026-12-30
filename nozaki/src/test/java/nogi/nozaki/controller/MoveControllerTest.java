package nogi.nozaki.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import nogi.nozaki.service.MatchService;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class MoveControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private MatchService matchService;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void whiteCanMovePawnAndTurnChangesToBlack() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(containsString("P")))
        .andExpect(jsonPath("$.turn").value("黒"));

    mockMvc.perform(get("/matches/" + matchId).param("playerName", "white-player"))
      .andExpect(content().string(containsString("id=\"turn\">黒")))
        .andExpect(content().string(containsString("data-board")));
  }

  @Test
  void firstLegalWhiteMoveStartsBlackClockWithTenMinutesEach() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.whiteTimeRemainingMs").value(600000))
        .andExpect(jsonPath("$.blackTimeRemainingMs").value(
            org.hamcrest.Matchers.lessThanOrEqualTo(600000)))
        .andExpect(jsonPath("$.clockStarted").value(true));

    var match = matchService.findMatch(matchId);
    org.junit.jupiter.api.Assertions.assertEquals(600000L, match.getWhiteTimeRemainingMs());
    org.junit.jupiter.api.Assertions.assertTrue(match.getBlackTimeRemainingMs() > 0L);
    org.junit.jupiter.api.Assertions.assertEquals(true, match.isClockStarted());
    org.junit.jupiter.api.Assertions.assertNotNull(match.getClockStartedAt());

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.whiteTimeRemainingMs").value(600000))
        .andExpect(jsonPath("$.blackTimeRemainingMs").value(
            org.hamcrest.Matchers.lessThanOrEqualTo(600000)))
        .andExpect(jsonPath("$.clockStarted").value(true));
  }

  @Test
  void legalMoveDeductsOnlyTheMovingSideAndSwitchesTheClock() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk());
    long oldStartedAt = System.currentTimeMillis() - 2500L;
    jdbcTemplate.update("UPDATE match_info SET blackTimeRemainingMs = ?, clockStartedAt = ? "
        + "WHERE matchId = ?", 600000L, oldStartedAt, matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "black-player").param("from", "12").param("to", "28"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.turn").value("白"))
        .andExpect(jsonPath("$.whiteTimeRemainingMs").value(600000))
        .andExpect(jsonPath("$.blackTimeRemainingMs",
            org.hamcrest.Matchers.lessThan(598000)))
        .andExpect(jsonPath("$.clockStarted").value(true));

    var match = matchService.findMatch(matchId);
    org.junit.jupiter.api.Assertions.assertTrue(match.getClockStartedAt() > oldStartedAt);
    org.junit.jupiter.api.Assertions.assertEquals(600000L, match.getWhiteTimeRemainingMs());
  }

  @Test
  void timeoutDuringMoveIsSavedAndSubsequentMovesAreRejected() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk());
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "black-player").param("from", "12").param("to", "28"))
        .andExpect(status().isOk());

    String boardBeforeTimeout = storedBoard(matchId);
    jdbcTemplate.update("UPDATE match_info SET whiteTimeRemainingMs = ?, clockStartedAt = ? "
        + "WHERE matchId = ?", 50L, 1L, matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "44"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("TIMEOUT"))
        .andExpect(jsonPath("$.winner").value("黒"))
        .andExpect(jsonPath("$.state").value("TIMEOUT_BLACK_WIN"))
        .andExpect(jsonPath("$.whiteTimeRemainingMs").value(0))
        .andExpect(jsonPath("$.clockStarted").value(false));

    org.junit.jupiter.api.Assertions.assertEquals(boardBeforeTimeout, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("TIMEOUT_BLACK_WIN", storedState(matchId));
    org.junit.jupiter.api.Assertions.assertEquals(2, moveCount(matchId));

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "44"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("対局は終了しています。"));
  }

  @Test
  void blackCannotMoveDuringWhiteTurn() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "black-player").param("from", "12").param("to", "28"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("相手の手番です。"));
  }

  @Test
  void illegalMoveDoesNotChangeBoardOrTurn() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "60"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("自分の駒がある場所には移動できません。"));

    mockMvc.perform(get("/matches/" + matchId).param("playerName", "white-player"))
      .andExpect(content().string(containsString("id=\"turn\">白")));
  }

  @Test
  void legalCaptureRemovesOpponentPiece() throws Exception {
    String matchId = createMatch("white-player");
    String board = ".".repeat(64);
    board = replace(board, 36, 'P');
    board = replace(board, 27, 'p');
    jdbcTemplate.update("UPDATE match_info SET board = ?, turn = ? WHERE matchId = ?",
        board, "", matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "36").param("to", "27"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(containsString("P")))
        .andExpect(jsonPath("$.turn").value("黒"));

    Integer historyCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM move_history WHERE matchId = ?", Integer.class, matchId);
    org.junit.jupiter.api.Assertions.assertEquals(1, historyCount);
  }

  @Test
  void enPassantUpdatesBoardForBothPlayersAndRecordsActualMoveSquares() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    String board = replace(position(60, 'K', 4, 'k', 28, 'P'), 27, 'p');
    savePosition(matchId, board, "白");
    insertMoveHistory(matchId, 1, "黒", 11, 27);
    String expectedBoard = replace(replace(replace(board, 28, '.'), 27, '.'), 19, 'P');

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "28").param("to", "19"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard))
        .andExpect(jsonPath("$.turn").value("黒"));

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard));
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard));

    org.junit.jupiter.api.Assertions.assertEquals(expectedBoard, storedBoard(matchId));
    var history = matchService.getMoveHistory(matchId);
    org.junit.jupiter.api.Assertions.assertEquals(2, history.size());
    org.junit.jupiter.api.Assertions.assertEquals(28, history.get(1).getMoveFrom());
    org.junit.jupiter.api.Assertions.assertEquals(19, history.get(1).getMoveTo());
  }

  @Test
  void expiredEnPassantIsRejectedWithoutChangingMatchOrHistory() throws Exception {
    String matchId = createMatch("white-player");
    String board = ".".repeat(64);
    board = replace(board, 60, 'K');
    board = replace(board, 4, 'k');
    board = replace(board, 28, 'P');
    board = replace(board, 27, 'p');
    board = replace(board, 44, 'P');
    board = replace(board, 20, 'p');
    savePosition(matchId, board, "白");
    insertMoveHistory(matchId, 1, "黒", 11, 27);
    insertMoveHistory(matchId, 2, "白", 52, 44);
    insertMoveHistory(matchId, 3, "黒", 12, 20);

    assertRejectedMoveLeavesMatchUnchanged(matchId, board, 28, 19, 3);
  }

  @Test
  void enPassantIsRejectedWhenPawnsAreNotAdjacentWithoutChangingMatchOrHistory()
      throws Exception {
    String matchId = createMatch("white-player");
    String board = replace(position(60, 'K', 4, 'k', 29, 'P'), 27, 'p');
    savePosition(matchId, board, "白");
    insertMoveHistory(matchId, 1, "黒", 11, 27);

    assertRejectedMoveLeavesMatchUnchanged(matchId, board, 29, 20, 1);
  }

  @Test
  void whiteCanPromoteToEachAllowedPiece() throws Exception {
    String[] promotions = {"queen", "rook", "bishop", "knight"};
    char[] pieces = {'Q', 'R', 'B', 'N'};

    for (int index = 0; index < promotions.length; index++) {
      String matchId = createMatch("white-player");
      String board = position(63, 'K', 7, 'k', 8, 'P');
      savePosition(matchId, board, "白");
      String expectedBoard = replace(replace(board, 8, '.'), 0, pieces[index]);

      mockMvc.perform(post("/matches/" + matchId + "/move")
          .param("playerName", "white-player").param("from", "8").param("to", "0")
          .param("promotion", promotions[index]))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.board").value(expectedBoard))
          .andExpect(jsonPath("$.turn").value("黒"));

      org.junit.jupiter.api.Assertions.assertEquals(expectedBoard, storedBoard(matchId));
      org.junit.jupiter.api.Assertions.assertEquals(1, moveCount(matchId));
    }
  }

  @Test
  void blackCanPromoteToEachAllowedPiece() throws Exception {
    String[] promotions = {"queen", "rook", "bishop", "knight"};
    char[] pieces = {'q', 'r', 'b', 'n'};

    for (int index = 0; index < promotions.length; index++) {
      String matchId = createMatch("white-player");
      matchService.joinMatch(matchId, "black-player");
      String board = position(0, 'K', 7, 'k', 48, 'p');
      savePosition(matchId, board, "黒");
      String expectedBoard = replace(replace(board, 48, '.'), 56, pieces[index]);

      mockMvc.perform(post("/matches/" + matchId + "/move")
          .param("playerName", "black-player").param("from", "48").param("to", "56")
          .param("promotion", promotions[index]))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.board").value(expectedBoard))
          .andExpect(jsonPath("$.turn").value("白"));

      org.junit.jupiter.api.Assertions.assertEquals(expectedBoard, storedBoard(matchId));
      org.junit.jupiter.api.Assertions.assertEquals(1, moveCount(matchId));
    }
  }

  @Test
  void missingOrUnsupportedPromotionDoesNotChangeMatchOrHistory() throws Exception {
    for (String promotion : new String[] {null, "king", "", "P"}) {
      String matchId = createMatch("white-player");
      String board = position(63, 'K', 7, 'k', 8, 'P');
      savePosition(matchId, board, "白");

      var request = post("/matches/" + matchId + "/move")
          .param("playerName", "white-player").param("from", "8").param("to", "0");
      if (promotion != null) {
        request.param("promotion", promotion);
      }

      mockMvc.perform(request)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.error").value("昇格先が不正です。"));

      org.junit.jupiter.api.Assertions.assertEquals(board, storedBoard(matchId));
      org.junit.jupiter.api.Assertions.assertEquals("白", storedTurn(matchId));
      org.junit.jupiter.api.Assertions.assertEquals("WAITING", storedState(matchId));
      org.junit.jupiter.api.Assertions.assertEquals(0, moveCount(matchId));
    }
  }

  @Test
  void promotedQueenCanCheckAndMoveAgain() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    String board = position(63, 'K', 7, 'k', 8, 'P');
    savePosition(matchId, board, "白");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "8").param("to", "0")
        .param("promotion", "queen"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CHECK"))
        .andExpect(jsonPath("$.state").value("CHECK_BLACK"));

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "black-player").param("from", "7").param("to", "14"))
        .andExpect(status().isOk());

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "0").param("to", "8"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(containsString("Q")));
  }

  @Test
  void finishedMatchRejectsAnyMove() throws Exception {
    String matchId = createMatch("white-player");
    jdbcTemplate.update("UPDATE match_info SET state = ? WHERE matchId = ?",
        "CHECKMATE_WHITE_WIN", matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("対局は終了しています。"));
  }

  @Test
  void whiteCanCastleKingsideAndBothPlayersReceiveUpdatedBoard() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    String board = replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'), 4, 'k');
    savePosition(matchId, board, "白");
    String expectedBoard = replace(replace(replace(board, 60, '.'), 63, '.'), 62, 'K');
    expectedBoard = replace(expectedBoard, 61, 'R');

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "60").param("to", "62"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard))
        .andExpect(jsonPath("$.turn").value("黒"));

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard));
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard));

    org.junit.jupiter.api.Assertions.assertEquals(expectedBoard, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("黒", storedTurn(matchId));
    org.junit.jupiter.api.Assertions.assertEquals(1, moveCount(matchId));
  }

  @Test
  void castlingByMovedRookDoesNotChangeMatchOrHistory() throws Exception {
    String matchId = createMatch("white-player");
    String board = replace(replace(replace(".".repeat(64), 60, 'K'), 63, 'R'), 4, 'k');
    savePosition(matchId, board, "白");
    insertMoveHistory(matchId, 1, "白", 63, 55);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "60").param("to", "62"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("不正な手です。"));

    org.junit.jupiter.api.Assertions.assertEquals(board, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("白", storedTurn(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("WAITING", storedState(matchId));
    org.junit.jupiter.api.Assertions.assertEquals(1, moveCount(matchId));
  }

  @Test
  void stalemateIsSavedAndBothPlayersReceiveDrawState() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    String board = position(13, 'K', 30, 'Q', 7, 'k');
    savePosition(matchId, board, "白");
    String expectedBoard = replace(board, 30, '.');
    expectedBoard = replace(expectedBoard, 22, 'Q');

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "30").param("to", "22"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard))
        .andExpect(jsonPath("$.status").value("STALEMATE"))
        .andExpect(jsonPath("$.winner").value(""))
        .andExpect(jsonPath("$.state").value("STALEMATE_DRAW"))
        .andExpect(jsonPath("$.turn").value("黒"));

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard))
        .andExpect(jsonPath("$.state").value("STALEMATE_DRAW"));
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board").value(expectedBoard))
        .andExpect(jsonPath("$.state").value("STALEMATE_DRAW"));

    org.junit.jupiter.api.Assertions.assertEquals(expectedBoard, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("黒", storedTurn(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("STALEMATE_DRAW", storedState(matchId));
  }

  @Test
  void moveAfterStalemateDoesNotChangeSavedMatch() throws Exception {
    String matchId = createMatch("white-player");
    String board = position(53, 'K', 46, 'Q', 7, 'k');
    savePosition(matchId, board, "黒");
    jdbcTemplate.update("UPDATE match_info SET state = ? WHERE matchId = ?",
        "STALEMATE_DRAW", matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "53").param("to", "44"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("対局は終了しています。"));

    org.junit.jupiter.api.Assertions.assertEquals(board, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("黒", storedTurn(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("STALEMATE_DRAW", storedState(matchId));
    org.junit.jupiter.api.Assertions.assertEquals(0, moveCount(matchId));
  }

  private String createMatch(String playerName) throws Exception {
    MvcResult result = mockMvc.perform(post("/matches/create").param("playerName", playerName))
        .andReturn();
    return result.getResponse().getRedirectedUrl().substring("/matches/".length(),
        result.getResponse().getRedirectedUrl().indexOf('?'));
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }

  private String position(int firstIndex, char firstPiece, int secondIndex, char secondPiece,
      int thirdIndex, char thirdPiece) {
    return replace(replace(replace(".".repeat(64), firstIndex, firstPiece), secondIndex,
        secondPiece), thirdIndex, thirdPiece);
  }

  private void savePosition(String matchId, String board, String turn) {
    jdbcTemplate.update("UPDATE match_info SET board = ?, turn = ? WHERE matchId = ?",
        board, turn, matchId);
  }

  private void insertMoveHistory(String matchId, int moveOrder, String turn, int moveFrom,
      int moveTo) {
    jdbcTemplate.update(
        "INSERT INTO move_history (matchId, moveOrder, turn, moveFrom, moveTo) VALUES (?, ?, ?, ?, ?)",
        matchId, moveOrder, turn, moveFrom, moveTo);
  }

  private void assertRejectedMoveLeavesMatchUnchanged(String matchId, String board, int from,
      int to, int expectedHistoryCount) throws Exception {
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", String.valueOf(from))
        .param("to", String.valueOf(to)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("不正な手です。"));

    org.junit.jupiter.api.Assertions.assertEquals(board, storedBoard(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("白", storedTurn(matchId));
    org.junit.jupiter.api.Assertions.assertEquals("WAITING", storedState(matchId));
    org.junit.jupiter.api.Assertions.assertEquals(expectedHistoryCount, moveCount(matchId));
  }

  private String storedBoard(String matchId) {
    return jdbcTemplate.queryForObject(
        "SELECT board FROM match_info WHERE matchId = ?", String.class, matchId);
  }

  private String storedTurn(String matchId) {
    return jdbcTemplate.queryForObject(
        "SELECT turn FROM match_info WHERE matchId = ?", String.class, matchId);
  }

  private String storedState(String matchId) {
    return jdbcTemplate.queryForObject(
        "SELECT state FROM match_info WHERE matchId = ?", String.class, matchId);
  }

  private int moveCount(String matchId) {
    return jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM move_history WHERE matchId = ?", Integer.class, matchId);
  }
}
