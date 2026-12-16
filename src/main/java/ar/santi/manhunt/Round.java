package ar.santi.manhunt;

import java.util.*;
import java.util.random.RandomGenerator;

final class Round {
  enum Goal {
    NETHER("Entrar al Nether"),
    END("Entrar al End"),
    DRAGON("Matar al dragón del End");
    final String label;

    Goal(String label) {
      this.label = label;
    }

    static Goal parse(String value) {
      return switch (value.toLowerCase(Locale.ROOT)) {
        case "1", "nether" -> NETHER;
        case "2", "end" -> END;
        case "3", "dragon", "dragón" -> DRAGON;
        default -> null;
      };
    }
  }

  enum Phase {
    WAIT("Esperando confirmaciones"),
    SEARCH("Buscando terreno"),
    TP("Teletransportando"),
    SETTLE("Preparando roles"),
    RUN("En juego");
    final String label;

    Phase(String label) {
      this.label = label;
    }
  }

  final List<UUID> players;
  final Set<UUID> ready = new HashSet<>();
  final Goal goal;
  Phase phase = Phase.WAIT;
  UUID runner;
  int ticks, freeze, next, attempts;
  boolean loading;

  Round(Collection<UUID> players, Goal goal, int timeout) {
    this.players = List.copyOf(players);
    if (this.players.size() < 2 || new HashSet<>(players).size() != this.players.size())
      throw new IllegalArgumentException("Se requieren al menos dos jugadores distintos");
    this.goal = Objects.requireNonNull(goal);
    ticks = timeout;
  }

  boolean confirm(UUID id) {
    return phase == Phase.WAIT && players.contains(id) && ready.add(id);
  }

  boolean allReady() {
    return ready.size() == players.size();
  }

  void start(RandomGenerator rng, int advantage) {
    runner = players.get(rng.nextInt(players.size()));
    phase = Phase.RUN;
    freeze = advantage;
  }

  boolean locked(UUID id) {
    return players.contains(id)
        && switch (phase) {
          case WAIT, SEARCH -> false;
          case TP, SETTLE -> true;
          case RUN -> freeze > 0 && !id.equals(runner);
        };
  }

  boolean releaseTick() {
    return phase == Phase.RUN && freeze > 0 && --freeze == 0;
  }

  boolean wins(UUID id, Goal achieved) {
    return phase == Phase.RUN && runner.equals(id) && goal == achieved;
  }

  boolean dies(UUID id) {
    return phase == Phase.RUN && runner.equals(id);
  }

  static int[] bounds(double center, double size, int radius) {
    double margin = Math.max(0.5, size / 2 - 1);
    return new int[] {
      (int) Math.ceil(Math.max(-radius, center - margin) - 0.5),
      (int) Math.floor(Math.min(radius, center + margin) - 0.5)
    };
  }
}
