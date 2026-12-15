package nogi.nozaki.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import nogi.nozaki.model.Match;
import nogi.nozaki.service.MatchService;

@Controller
public class HistoryController {

  private final MatchService matchService;

  public HistoryController(MatchService matchService) {
    this.matchService = matchService;
  }

  @GetMapping("/matches/{matchId}/history")
  public String history(@PathVariable String matchId, Model model) {
    Match match = matchService.findMatch(matchId);
    if (match == null || match.getState() == null
        || (!match.getState().startsWith("CHECKMATE")
            && !match.getState().equals("STALEMATE_DRAW"))) {
      model.addAttribute("matchNotAvailable", true);
      model.addAttribute("matchId", matchId);
      return "history";
    }

    model.addAttribute("match", match);
    model.addAttribute("moves", matchService.getMoveHistory(matchId));
    List<String> boardSquares = new ArrayList<>();
    for (char square : match.getBoard().toCharArray()) {
      boardSquares.add(String.valueOf(square));
    }
    model.addAttribute("boardSquares", boardSquares);
    model.addAttribute("winner", "STALEMATE_DRAW".equals(match.getState())
        ? "引き分け"
        : (match.getState().endsWith("WHITE_WIN") ? "白" : "黒"));
    model.addAttribute("reason", "STALEMATE_DRAW".equals(match.getState())
        ? "ステイルメイト"
        : "チェックメイト");
    return "history";
  }
}
