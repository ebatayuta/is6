package nogi.nozaki.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class LegalMovesControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private MatchService matchService;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void whiteCanReadLegalMovesForPawnOnTheirTurn() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(get("/matches/" + matchId + "/legal-moves")
        .param("playerName", "white-player").param("from", "52"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].to", containsInAnyOrder(36, 44)))
        .andExpect(jsonPath("$[*].capture", containsInAnyOrder(false, false)));
  }

  @Test
  void legalMoveResponseDistinguishesCaptureFromEmptySquare() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    String board = position(60, 'K', 4, 'k', 40, 'R');
    board = replace(board, 32, 'p');
    savePosition(matchId, board, "白");

    mockMvc.perform(get("/matches/" + matchId + "/legal-moves")
        .param("playerName", "white-player").param("from", "40"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].to").value(32))
        .andExpect(jsonPath("$[0].capture").value(true))
        .andExpect(jsonPath("$[1].capture").value(false));
  }

  @Test
  void legalMovesRejectWrongTurnUnknownPlayerAndUnknownMatch() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");

    mockMvc.perform(get("/matches/" + matchId + "/legal-moves")
        .param("playerName", "black-player").param("from", "12"))
        .andExpect(status().isConflict());
    mockMvc.perform(get("/matches/" + matchId + "/legal-moves")
        .param("playerName", "unknown-player").param("from", "12"))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/matches/missing-match/legal-moves")
        .param("playerName", "white-player").param("from", "52"))
        .andExpect(status().isNotFound());
  }

  @Test
  void selectingOpponentPieceReturnsNoLegalMoves() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(get("/matches/" + matchId + "/legal-moves")
        .param("playerName", "white-player").param("from", "0"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
  }

  private String createMatch(String playerName) throws Exception {
    MvcResult result = mockMvc.perform(post("/matches/create").param("playerName", playerName))
        .andReturn();
    String redirectUrl = result.getResponse().getRedirectedUrl();
    return redirectUrl.substring("/matches/".length(), redirectUrl.indexOf('?'));
  }

  private String position(int firstIndex, char firstPiece, int secondIndex, char secondPiece,
      int thirdIndex, char thirdPiece) {
    return replace(replace(replace(".".repeat(64), firstIndex, firstPiece), secondIndex,
        secondPiece), thirdIndex, thirdPiece);
  }

  private String replace(String board, int index, char piece) {
    StringBuilder result = new StringBuilder(board);
    result.setCharAt(index, piece);
    return result.toString();
  }

  private void savePosition(String matchId, String board, String turn) {
    jdbcTemplate.update("UPDATE match_info SET board = ?, turn = ? WHERE matchId = ?",
        board, turn, matchId);
  }
}
