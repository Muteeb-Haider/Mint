package com.mint.domain.transfer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferStateMachineTest {

    @Test
    void theHappyPathIsFullyAllowed() {
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.CREATED, TransferStatus.VALIDATING)).isTrue();
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.VALIDATING, TransferStatus.RISK_CHECK)).isTrue();
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.RISK_CHECK, TransferStatus.PROCESSING)).isTrue();
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.PROCESSING, TransferStatus.COMPLETED)).isTrue();
    }

    @Test
    void reviewPathAllowsApprovalOrRejection() {
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.RISK_CHECK, TransferStatus.REQUIRES_REVIEW)).isTrue();
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.REQUIRES_REVIEW, TransferStatus.PROCESSING)).isTrue();
        assertThat(TransferStateMachine.isValidTransition(TransferStatus.REQUIRES_REVIEW, TransferStatus.FAILED)).isTrue();
    }

    @Test
    void terminalStatesCompletedAndFailedCanOnlyBeReversed() {
        assertThat(TransferStateMachine.allowedNextStates(TransferStatus.COMPLETED)).containsExactly(TransferStatus.REVERSED);
        assertThat(TransferStateMachine.allowedNextStates(TransferStatus.FAILED)).containsExactly(TransferStatus.REVERSED);
    }

    @Test
    void reversedIsFullyTerminal() {
        assertThat(TransferStateMachine.allowedNextStates(TransferStatus.REVERSED)).isEmpty();
    }

    @Test
    void cannotSkipDirectlyFromCreatedToCompleted() {
        assertThatThrownBy(() -> TransferStateMachine.transition(TransferStatus.CREATED, TransferStatus.COMPLETED))
                .isInstanceOf(InvalidTransferStateTransitionException.class);
    }

    @Test
    void cannotGoBackwardsFromProcessingToValidating() {
        assertThatThrownBy(() -> TransferStateMachine.transition(TransferStatus.PROCESSING, TransferStatus.VALIDATING))
                .isInstanceOf(InvalidTransferStateTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(TransferStatus.class)
    void everyStateHasAnExplicitEntryInTheTransitionTable(TransferStatus status) {
        // allowedNextStates must never throw and must return a defined (possibly empty) set,
        // guaranteeing there is no state the machine hasn't deliberately accounted for.
        assertThat(TransferStateMachine.allowedNextStates(status)).isNotNull();
    }
}
