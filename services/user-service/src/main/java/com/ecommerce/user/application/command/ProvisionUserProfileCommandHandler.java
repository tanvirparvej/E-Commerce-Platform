package com.ecommerce.user.application.command;

import com.ecommerce.user.domain.model.ProcessedEvent;
import com.ecommerce.user.domain.model.UserProfile;
import com.ecommerce.user.domain.repository.ProcessedEventRepository;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles idempotent customer profile creation upon receiving {@code auth.user.registered} events.
 */
@Service
public class ProvisionUserProfileCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(ProvisionUserProfileCommandHandler.class);

    private final UserProfileWriteRepository userProfileWriteRepository;
    private final ProcessedEventRepository processedEventRepository;

    public ProvisionUserProfileCommandHandler(
            UserProfileWriteRepository userProfileWriteRepository,
            ProcessedEventRepository processedEventRepository
    ) {
        this.userProfileWriteRepository = userProfileWriteRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void handle(ProvisionUserProfileCommand command) {
        if (processedEventRepository.existsById(command.eventId())) {
            log.debug("Skipping duplicate UserRegisteredEvent eventId={}", command.eventId());
            return;
        }

        if (!userProfileWriteRepository.existsById(command.userId())) {
            UserProfile profile = new UserProfile(
                    command.userId(),
                    command.email(),
                    command.firstName(),
                    command.lastName()
            );
            userProfileWriteRepository.save(profile);
            log.info("Provisioned user profile for userId={} email={}", command.userId(), command.email());
        } else {
            log.debug("User profile already exists for userId={}, marking eventId={} processed",
                    command.userId(), command.eventId());
        }

        processedEventRepository.save(new ProcessedEvent(command.eventId(), command.eventType()));
    }
}
