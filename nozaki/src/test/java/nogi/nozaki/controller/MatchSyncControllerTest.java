package nogi.nozaki.controller;

import static org.hamcrest.Matchers.equalTo;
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
class MatchSyncControllerTest {

  private static final String INITIAL_BOARD =
      "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private MatchService matchService;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void bothPlayersCanReadLatestMovesWithoutReloadingTheMatchPage() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk());

    String afterWhiteMove = move(INITIAL_BOARD, 52, 36, 'P');
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board", equalTo(afterWhiteMove)))
        .andExpect(jsonPath("$.turn", equalTo("黒")))
        .andExpect(jsonPath("$.state", equalTo("ONGOING")));

    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "black-player").param("from", "12").param("to", "28"))
        .andExpect(status().isOk());

    String afterBlackMove = move(afterWhiteMove, 12, 28, 'p');
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board", equalTo(afterBlackMove)))
        .andExpect(jsonPath("$.turn", equalTo("白")))
        .andExpect(jsonPath("$.state", equalTo("ONGOING")));
  }

  @Test
  void bothPlayersCanReadCheckmateStateAndWinner() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    jdbcTemplate.update("UPDATE match_info SET state = ?, turn = ? WHERE matchId = ?",
        "CHECKMATE_BLACK_WIN", "白", matchId);

    for (String playerName : new String[] { "white-player", "black-player" }) {
      mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", playerName))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status", equalTo("CHECKMATE")))
          .andExpect(jsonPath("$.winner", equalTo("黒")))
          .andExpect(jsonPath("$.state", equalTo("CHECKMATE_BLACK_WIN")));
    }
  }

  @Test
  void syncReturnsInitialBoardAndWhiteTurnForNewMatch() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.board", equalTo(INITIAL_BOARD)))
        .andExpect(jsonPath("$.turn", equalTo("白")))
        .andExpect(jsonPath("$.state", equalTo("WAITING")));
  }

  @Test
  void syncDeductsOnlyCurrentPlayersTimeAndKeepsClockAcrossRejoin() throws Exception {
    String matchId = createMatch("white-player");
    matchService.joinMatch(matchId, "black-player");
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk());
    jdbcTemplate.update("UPDATE match_info SET blackTimeRemainingMs = ?, clockStartedAt = ? "
        + "WHERE matchId = ?", 543210L, System.currentTimeMillis() - 2500L, matchId);

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.whiteTimeRemainingMs", equalTo(600000)))
        .andExpect(jsonPath("$.blackTimeRemainingMs", org.hamcrest.Matchers.lessThan(543210)))
        .andExpect(jsonPath("$.clockStarted", equalTo(true)));

    long blackTimeAfterSync = matchService.findMatch(matchId).getBlackTimeRemainingMs();
    matchService.rejoinMatch(matchId, "black-player");
    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "black-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.blackTimeRemainingMs", org.hamcrest.Matchers.lessThan(543210)))
        .andExpect(jsonPath("$.blackTimeRemainingMs",
            org.hamcrest.Matchers.greaterThan((int) (blackTimeAfterSync - 1000L))));
  }

  @Test
  void syncFinalizesTimeoutAndReportsTheWinner() throws Exception {
    String matchId = createMatch("white-player");
    mockMvc.perform(post("/matches/" + matchId + "/move")
        .param("playerName", "white-player").param("from", "52").param("to", "36"))
        .andExpect(status().isOk());
    jdbcTemplate.update("UPDATE match_info SET blackTimeRemainingMs = ?, clockStartedAt = ? "
        + "WHERE matchId = ?", 10L, 1L, matchId);

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", equalTo("TIMEOUT")))
        .andExpect(jsonPath("$.winner", equalTo("白")))
        .andExpect(jsonPath("$.state", equalTo("TIMEOUT_WHITE_WIN")))
        .andExpect(jsonPath("$.blackTimeRemainingMs", equalTo(0)))
        .andExpect(jsonPath("$.clockStarted", equalTo(false)));

    var match = matchService.findMatch(matchId);
    org.junit.jupiter.api.Assertions.assertEquals("TIMEOUT_WHITE_WIN", match.getState());
    org.junit.jupiter.api.Assertions.assertEquals(0L, match.getBlackTimeRemainingMs());
  }

  @Test
  void matchPageRendersUpdatableMatchStateField() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(get("/matches/" + matchId).param("playerName", "white-player"))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString(
            "id=\"match-state\">WAITING</span>")));
  }

  @Test
  void syncRejectsUnknownPlayersAndMatches() throws Exception {
    String matchId = createMatch("white-player");

    mockMvc.perform(get("/matches/" + matchId + "/sync").param("playerName", "unknown-player"))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/matches/missing-match/sync").param("playerName", "white-player"))
        .andExpect(status().isNotFound());
  }

  private String createMatch(String playerName) throws Exception {
    MvcResult result = mockMvc.perform(post("/matches/create").param("playerName", playerName))
        .andReturn();
    String redirectUrl = result.getResponse().getRedirectedUrl();
    return redirectUrl.substring("/matches/".length(), redirectUrl.indexOf('?'));
  }

  private String move(String board, int from, int to, char piece) {
    StringBuilder moved = new StringBuilder(board);
    moved.setCharAt(from, '.');
    moved.setCharAt(to, piece);
    return moved.toString();
  }
}