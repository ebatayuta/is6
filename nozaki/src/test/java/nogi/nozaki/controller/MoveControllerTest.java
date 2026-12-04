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
  void finishedMatchRejectsAnyMove() throws Exception {
    String matchId = createMatch("white-player");
    jdbcTemplate.update("UPDATE match_info SET state = ? WHERE matchId = ?",
        "CHECKMATE_WHITE_WIN", matchId);

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("対局は終了しています。"));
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
}
