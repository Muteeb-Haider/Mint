package com.mint.domain.transfer;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The single source of truth for which {@link TransferStatus} transitions
 * are legal. A transfer moves strictly forward through validation, risk
 * assessment, and processing; the only way "backward" is an explicit
 * reversal of a transfer that already reached a final state, posted as a
 * new event rather than un-doing history:
 *
 * <pre>
 * CREATED -&gt; VALIDATING -&gt; RISK_CHECK -&gt; PROCESSING -&gt; COMPLETED -&gt; REVERSED
 *    |            |             |             |
 *    v            v             v             v
 *  FAILED       FAILED    REQUIRES_REVIEW    FAILED -&gt; REVERSED
 *                               |
 *                        PROCESSING / FAILED
 * </pre>
 *
 * <p>{@code REVERSED} is terminal. {@code REQUIRES_REVIEW} exists so a
 * human (or a slower async check) can approve or reject a transfer the risk
 * engine flagged, without the transfer ever having entered {@code
 * PROCESSING} un-reviewed.
 */
public final class TransferStateMachine {

    private static final Map<TransferStatus, Set<TransferStatus>> ALLOWED = buildAllowedTransitions();

    private TransferStateMachine() {}

    private static Map<TransferStatus, Set<TransferStatus>> buildAllowedTransitions() {
        Map<TransferStatus, Set<TransferStatus>> map = new EnumMap<>(TransferStatus.class);
        map.put(TransferStatus.CREATED, EnumSet.of(TransferStatus.VALIDATING, TransferStatus.FAILED));
        map.put(TransferStatus.VALIDATING, EnumSet.of(TransferStatus.RISK_CHECK, TransferStatus.FAILED));
        map.put(
                TransferStatus.RISK_CHECK,
                EnumSet.of(TransferStatus.PROCESSING, TransferStatus.REQUIRES_REVIEW, TransferStatus.FAILED));
        map.put(
                TransferStatus.REQUIRES_REVIEW,
                EnumSet.of(TransferStatus.PROCESSING, TransferStatus.FAILED));
        map.put(TransferStatus.PROCESSING, EnumSet.of(TransferStatus.COMPLETED, TransferStatus.FAILED));
        map.put(TransferStatus.COMPLETED, EnumSet.of(TransferStatus.REVERSED));
        map.put(TransferStatus.FAILED, EnumSet.of(TransferStatus.REVERSED));
        map.put(TransferStatus.REVERSED, EnumSet.noneOf(TransferStatus.class));
        return Map.copyOf(map);
    }

    public static boolean isValidTransition(TransferStatus from, TransferStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static TransferStatus transition(TransferStatus from, TransferStatus to) {
        if (!isValidTransition(from, to)) {
            throw new InvalidTransferStateTransitionException(from, to);
        }
        return to;
    }

    public static Set<TransferStatus> allowedNextStates(TransferStatus from) {
        return ALLOWED.getOrDefault(from, Set.of());
    }
}
