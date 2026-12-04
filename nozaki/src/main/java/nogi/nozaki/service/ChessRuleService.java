package nogi.nozaki.service;

import org.springframework.stereotype.Service;

@Service
public class ChessRuleService {

  public MoveResult move(String board, String turn, String playerColor, int from, int to) {
    return move(board, turn, playerColor, from, to, null);
  }

  public MoveResult move(String board, String turn, String playerColor, int from, int to,
      String promotion) {
    validateBoard(board);
    validateSquare(from);
    validateSquare(to);
    if (from == to) {
      throw new IllegalMoveException("移動元と移動先が同じです。");
    }

    String currentTurn = turn == null || turn.isEmpty() ? "白" : turn;
    if (!currentTurn.equals(playerColor)) {
      throw new IllegalMoveException("相手の手番です。");
    }

    char piece = board.charAt(from);
    char target = board.charAt(to);
    if (piece == '.') {
      throw new IllegalMoveException("移動元に駒がありません。");
    }
    if (!belongsTo(piece, playerColor)) {
      throw new IllegalMoveException("自分の駒を選択してください。");
    }
    if (target != '.' && belongsTo(target, playerColor)) {
      throw new IllegalMoveException("自分の駒がある場所には移動できません。");
    }
    if (Character.toLowerCase(target) == 'k') {
      throw new IllegalMoveException("王を直接取ることはできません。");
    }
    if (!isLegalMove(board, piece, from, to, target)) {
      throw new IllegalMoveException("不正な手です。");
    }

    char movedPiece = piece;
    if (Character.toLowerCase(piece) == 'p' && isPromotionSquare(piece, to / 8)) {
      movedPiece = promotionPiece(promotion, playerColor);
    }

    StringBuilder movedBoard = new StringBuilder(board);
    movedBoard.setCharAt(from, '.');
    movedBoard.setCharAt(to, movedPiece);
    String moved = movedBoard.toString();

    if (isInCheck(moved, playerColor)) {
      throw new IllegalMoveException("自分の王がチェックされています。");
    }

    String nextTurn = playerColor.equals("白") ? "黒" : "白";
    if (isInCheck(moved, nextTurn)) {
      if (!hasLegalMove(moved, nextTurn)) {
        String winner = playerColor;
        String state = "CHECKMATE_" + (winner.equals("白") ? "WHITE_WIN" : "BLACK_WIN");
        return new MoveResult(moved, nextTurn, "CHECKMATE", winner, state);
      }
      return new MoveResult(moved, nextTurn, "CHECK", "", "CHECK_" + (nextTurn.equals("白") ? "WHITE" : "BLACK"));
    }
    return new MoveResult(moved, nextTurn, "", "", "ONGOING");
  }

  private boolean isPromotionSquare(char pawn, int row) {
    return Character.isUpperCase(pawn) ? row == 0 : row == 7;
  }

  private char promotionPiece(String promotion, String playerColor) {
    if (promotion == null) {
      throw new IllegalMoveException("昇格先が不正です。");
    }

    char piece = switch (promotion) {
      case "queen" -> 'q';
      case "rook" -> 'r';
      case "bishop" -> 'b';
      case "knight" -> 'n';
      default -> throw new IllegalMoveException("昇格先が不正です。");
    };
    return playerColor.equals("白") ? Character.toUpperCase(piece) : piece;
  }

  private boolean isLegalMove(String board, char piece, int from, int to, char target) {
    int fromRow = from / 8;
    int fromColumn = from % 8;
    int toRow = to / 8;
    int toColumn = to % 8;
    int rowDistance = Math.abs(toRow - fromRow);
    int columnDistance = Math.abs(toColumn - fromColumn);

    return switch (Character.toLowerCase(piece)) {
      case 'p' -> pawnMove(piece, fromRow, fromColumn, toRow, toColumn, target, board);
      case 'n' -> (rowDistance == 2 && columnDistance == 1)
          || (rowDistance == 1 && columnDistance == 2);
      case 'b' -> rowDistance == columnDistance && pathIsClear(board, from, to);
      case 'r' -> (fromRow == toRow || fromColumn == toColumn) && pathIsClear(board, from, to);
      case 'q' -> (fromRow == toRow || fromColumn == toColumn || rowDistance == columnDistance)
          && pathIsClear(board, from, to);
      case 'k' -> rowDistance <= 1 && columnDistance <= 1;
      default -> false;
    };
  }

  private boolean pawnMove(char piece, int fromRow, int fromColumn, int toRow, int toColumn,
      char target, String board) {
    int direction = Character.isUpperCase(piece) ? -1 : 1;
    int startRow = Character.isUpperCase(piece) ? 6 : 1;
    int rowDifference = toRow - fromRow;
    int columnDifference = Math.abs(toColumn - fromColumn);
    if (columnDifference == 0 && target == '.' && rowDifference == direction) {
      return true;
    }
    if (columnDifference == 0 && target == '.' && fromRow == startRow
        && rowDifference == direction * 2) {
      int middleSquare = (fromRow + direction) * 8 + fromColumn;
      return board.charAt(middleSquare) == '.';
    }
    return columnDifference == 1 && rowDifference == direction && target != '.'
        && !belongsTo(target, Character.isUpperCase(piece) ? "白" : "黒");
  }

  private boolean pathIsClear(String board, int from, int to) {
    int rowStep = Integer.compare(to / 8, from / 8);
    int columnStep = Integer.compare(to % 8, from % 8);
    int row = from / 8 + rowStep;
    int column = from % 8 + columnStep;
    while (row != to / 8 || column != to % 8) {
      if (board.charAt(row * 8 + column) != '.') {
        return false;
      }
      row += rowStep;
      column += columnStep;
    }
    return true;
  }

  private boolean belongsTo(char piece, String playerColor) {
    return playerColor.equals("白") == Character.isUpperCase(piece);
  }

  private boolean hasLegalMove(String board, String playerColor) {
    for (int from = 0; from < 64; from++) {
      char piece = board.charAt(from);
      if (piece == '.' || !belongsTo(piece, playerColor)) {
        continue;
      }
      for (int to = 0; to < 64; to++) {
        char target = board.charAt(to);
        if (target != '.' && belongsTo(target, playerColor)) {
          continue;
        }
        if (Character.toLowerCase(target) == 'k') {
          continue;
        }
        if (!isLegalMove(board, piece, from, to, target)) {
          continue;
        }
        StringBuilder movedBoard = new StringBuilder(board);
        movedBoard.setCharAt(from, '.');
        movedBoard.setCharAt(to, piece);
        if (!isInCheck(movedBoard.toString(), playerColor)) {
          return true;
        }
      }
    }
    return false;
  }

  private boolean isInCheck(String board, String playerColor) {
    char king = playerColor.equals("白") ? 'K' : 'k';
    int kingSquare = board.indexOf(String.valueOf(king));
    if (kingSquare < 0) {
      return false;
    }

    for (int from = 0; from < 64; from++) {
      char piece = board.charAt(from);
      if (piece == '.' || belongsTo(piece, playerColor)) {
        continue;
      }
      char target = board.charAt(kingSquare);
      if (isLegalMove(board, piece, from, kingSquare, target)
          && Character.toLowerCase(piece) != 'p') {
        return true;
      }
      if (Character.toLowerCase(piece) == 'p'
          && pawnMove(piece, from / 8, from % 8, kingSquare / 8, kingSquare % 8, target, board)) {
        return true;
      }
    }
    return false;
  }

  private void validateBoard(String board) {
    if (board == null || board.length() != 64) {
      throw new IllegalMoveException("盤面が不正です。");
    }
  }

  private void validateSquare(int square) {
    if (square < 0 || square >= 64) {
      throw new IllegalMoveException("盤面の範囲外です。");
    }
  }

  public record MoveResult(String board, String turn, String status, String winner, String state) {
  }

  public static class IllegalMoveException extends RuntimeException {
    public IllegalMoveException(String message) {
      super(message);
    }
  }
}
