package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.EventReplayService;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The initial load of other services: {@code POST /event-replays}, public as {@code
 * /api/v1/inventario/event-replays}. The events go out with the outbox, a moment later.
 */
@RestController
public class EventReplayController {

    private final EventReplayService replays;

    public EventReplayController(EventReplayService replays) {
        this.replays = replays;
    }

    @PostMapping("/event-replays")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasAuthority('" + Permissions.EVENTS_REPLAY + "')")
    public EventReplayResponse replay() {
        var replayed = replays.replay();
        return new EventReplayResponse(replayed.units(), replayed.items(), replayed.costs());
    }
}
