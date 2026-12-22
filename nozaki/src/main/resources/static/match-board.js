(function () {
  const boardElement = document.getElementById("board");
  if (!boardElement) {
    return;
  }

  const pieces = {
    "P": "♙", "N": "♘", "B": "♗", "R": "♖", "Q": "♕", "K": "♔",
    "p": "♟", "n": "♞", "b": "♝", "r": "♜", "q": "♛", "k": "♚"
  };
  const promotionDialog = document.getElementById("promotion-dialog");
  let selectedIndex = null;
  let legalMoves = new Map();
  let selectionRequestVersion = 0;
  let pendingPromotionMove = null;
  let movePending = false;
  let requestVersion = 0;
  const syncIntervalMs = 1000;

  function renderMatchState(result) {
    const stateElement = document.getElementById("match-state");
    if (!stateElement) {
      return;
    }

    const state = result && result.state ? result.state : boardElement.dataset.matchState;
    const winner = result && result.winner
      ? result.winner
      : state && state.includes("WHITE_WIN") ? "白"
        : state && state.includes("BLACK_WIN") ? "黒" : "";
    stateElement.textContent = winner ? `${state}（勝者: ${winner}側）` : state;
  }

  function renderStatus(result) {
    renderMatchState(result);
    const statusElement = document.getElementById("match-status");
    if (!statusElement) return;

    if (result && result.status === "RESIGN") {
      statusElement.textContent = `投了 勝者: ${result.winner === "白" ? "白側" : "黒側"}`;
      boardElement.dataset.matchState = result.state;
    } else if (result && result.status === "CHECKMATE") {
      statusElement.textContent = `チェックメイト 勝者: ${result.winner === "白" ? "白側" : "黒側"}`;
      boardElement.dataset.matchState = result.state;
    } else if (result && result.status === "STALEMATE") {
      statusElement.textContent = "ステイルメイト 引き分け";
      boardElement.dataset.matchState = result.state;
    } else if (result && result.status === "CHECK") {
      statusElement.textContent = "チェック";
    } else if (isFinished()) {
      if (boardElement.dataset.matchState === "STALEMATE_DRAW") {
        statusElement.textContent = "対局終了 ステイルメイト 引き分け";
      } else {
        const resign = boardElement.dataset.matchState.startsWith("RESIGN");
        statusElement.textContent = `${resign ? "投了" : "対局終了"} 勝者: ${boardElement.dataset.matchState.includes("WHITE_WIN") ? "白側" : "黒側"}`;
      }
    } else {
      statusElement.textContent = "対局中";
    }
  }

  function isFinished() {
    const state = boardElement.dataset.matchState;
    return state && (state.startsWith("CHECKMATE")
      || state.startsWith("RESIGN") || state === "STALEMATE_DRAW");
  }

  function renderBoard() {
    boardElement.replaceChildren();
    const board = boardElement.dataset.board;
    const blackPerspective = boardElement.dataset.playerColor === "黒";
    const finished = isFinished();
    resignButton.disabled = finished;
    for (let displayIndex = 0; displayIndex < board.length; displayIndex += 1) {
      const index = blackPerspective ? board.length - 1 - displayIndex : displayIndex;
      const square = document.createElement("button");
      square.type = "button";
      square.className = "square";
      square.dataset.squareIndex = String(index);
      square.setAttribute("role", "gridcell");
      square.setAttribute("aria-label", `盤面 ${index + 1}`);
      square.textContent = pieces[board[index]] || "";
      square.disabled = finished;
      if (index === selectedIndex) {
        square.classList.add("selected");
      }
      const legalMove = legalMoves.get(index);
      if (legalMove) {
        square.classList.add(legalMove.capture ? "legal-capture" : "legal-move");
      }
      square.addEventListener("click", () => selectSquare(index));
      boardElement.appendChild(square);
    }
  }

  function applyMatchState(result) {
    boardElement.dataset.board = result.board;
    boardElement.dataset.matchState = result.state;
    document.getElementById("turn").textContent = result.turn;
    selectedIndex = null;
    legalMoves.clear();
    selectionRequestVersion += 1;
    renderStatus(result);
    renderBoard();
  }

  function matchStateChanged(result) {
    return boardElement.dataset.board !== result.board
      || boardElement.dataset.matchState !== result.state
      || document.getElementById("turn").textContent !== result.turn;
  }

  function syncMatch() {
    if (movePending) {
      window.setTimeout(syncMatch, syncIntervalMs);
      return;
    }

    const version = requestVersion;
    const query = new URLSearchParams({ playerName: boardElement.dataset.playerName });
    fetch(`/matches/${boardElement.dataset.matchId}/sync?${query}`)
      .then(async (response) => {
        const result = await response.json();
        if (!response.ok) {
          throw new Error(result.error);
        }
        if (version === requestVersion && !movePending && matchStateChanged(result)) {
          applyMatchState(result);
        }
      })
      .catch(() => {
        // 通信切断時の通知・復旧はIssue #8の対象外。
      })
      .finally(() => {
        if (!isFinished()) {
          window.setTimeout(syncMatch, syncIntervalMs);
        }
      });
  }

  function selectSquare(index) {
    if (isFinished() || movePending) {
      return;
    }

    if (!isOwnTurn()) {
      return;
    }

    const piece = boardElement.dataset.board[index];
    if (isOwnPiece(piece)) {
      if (selectedIndex === index) {
        clearSelection();
      } else {
        selectedIndex = index;
        legalMoves.clear();
        const requestVersion = ++selectionRequestVersion;
        renderBoard();
        loadLegalMoves(index, requestVersion);
      }
      return;
    }

    if (selectedIndex === null) {
      return;
    }

    const from = selectedIndex;
    selectedIndex = null;
    legalMoves.clear();
    selectionRequestVersion += 1;
    renderBoard();
    if (isPromotionMove(from, index)) {
      pendingPromotionMove = { from, to: index };
      promotionDialog.showModal();
      return;
    }
    submitMove(from, index);
  }

  function isOwnTurn() {
    return document.getElementById("turn").textContent === boardElement.dataset.playerColor;
  }

  function isOwnPiece(piece) {
    if (!piece || piece === ".") {
      return false;
    }
    return boardElement.dataset.playerColor === "白"
      ? piece === piece.toUpperCase()
      : piece === piece.toLowerCase();
  }

  function clearSelection() {
    selectedIndex = null;
    legalMoves.clear();
    selectionRequestVersion += 1;
    renderBoard();
  }

  function loadLegalMoves(from, version) {
    const query = new URLSearchParams({
      playerName: boardElement.dataset.playerName,
      from: String(from)
    });
    fetch(`/matches/${boardElement.dataset.matchId}/legal-moves?${query}`)
      .then(async (response) => {
        const result = await response.json();
        if (!response.ok) {
          throw new Error(result.error);
        }
        if (version === selectionRequestVersion && selectedIndex === from && !movePending) {
          legalMoves = new Map(result.map((move) => [move.to, move]));
          renderBoard();
        }
      })
      .catch((error) => {
        if (version === selectionRequestVersion && selectedIndex === from) {
          document.getElementById("move-error").textContent = error.message;
        }
      });
  }

  function isPromotionMove(from, to) {
    const piece = boardElement.dataset.board[from];
    return (piece === "P" && to < 8) || (piece === "p" && to >= 56);
  }

  function cancelPromotion() {
    pendingPromotionMove = null;
    if (promotionDialog.open) {
      promotionDialog.close();
    }
    renderBoard();
  }

  promotionDialog.querySelectorAll("[data-promotion]").forEach((button) => {
    button.addEventListener("click", () => {
      const move = pendingPromotionMove;
      pendingPromotionMove = null;
      promotionDialog.close();
      if (move) {
        submitMove(move.from, move.to, button.dataset.promotion);
      }
    });
  });
  promotionDialog.querySelector("[data-promotion-cancel]")
    .addEventListener("click", cancelPromotion);
  promotionDialog.addEventListener("cancel", (event) => {
    event.preventDefault();
    cancelPromotion();
  });

  function submitMove(from, to, promotion) {
    if (movePending) {
      return;
    }

    selectedIndex = null;
    legalMoves.clear();
    selectionRequestVersion += 1;
    renderBoard();
    movePending = true;
    const version = ++requestVersion;
    const body = new URLSearchParams({
      playerName: boardElement.dataset.playerName,
      from: String(from),
      to: String(to)
    });
    if (promotion) {
      body.set("promotion", promotion);
    }
    fetch(`/matches/${boardElement.dataset.matchId}/move`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body
    }).then(async (response) => {
      const result = await response.json();
      if (!response.ok) {
        throw new Error(result.error);
      }
      if (version === requestVersion) {
        applyMatchState(result);
      }
      document.getElementById("move-error").textContent = "";
    }).catch((error) => {
      document.getElementById("move-error").textContent = error.message;
      renderBoard();
    }).finally(() => {
      movePending = false;
    });
  }

  const resignButton = document.getElementById("resign-button");
  resignButton.addEventListener("click", () => {
    if (!isFinished() && window.confirm("投了しますか？")) {
      const body = new URLSearchParams({ playerName: boardElement.dataset.playerName });
      fetch(`/matches/${boardElement.dataset.matchId}/resign`, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
      }).then(async (response) => {
        const result = await response.json();
        if (!response.ok) throw new Error(result.error);
        applyMatchState(result);
      }).catch((error) => {
        document.getElementById("move-error").textContent = error.message;
      });
    }
  });

  renderStatus();
  renderBoard();
  window.setTimeout(syncMatch, syncIntervalMs);
})();
