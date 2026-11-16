package ru.app.classification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.classification.dto.Classification;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.enums.ClassifiedBy;
import ru.app.persistence.repository.RawItemRepository;

import java.util.List;

/**
 * Writes the outcome of rule-based classification onto raw items: the
 * status, who set it, the score and the signals behind it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RawItemClassificationService {

    private static final String SIGNAL_SEPARATOR = ",";

    private final RawItemClassifierCreator classifier;
    private final RawItemRepository rawItemRepository;

    /**
     * Classifies the item from its current text, event date and its
     * source's kind. The item's source must be set.
     *
     * @return true if the status changed
     */
    public boolean classify(RawItemEntity item) {
        Classification classification = classifier.classify(
                item.getSource().getKind(), item.getText(), item.getEventDate() != null);

        boolean statusChanged = item.getStatus() != classification.status();
        item.setStatus(classification.status());
        item.setClassifiedBy(ClassifiedBy.RULES);
        item.setEventScore(classification.score());
        item.setEventSignals(classification.signals().isEmpty()
                ? null
                : String.join(SIGNAL_SEPARATOR, classification.signals()));
        return statusChanged;
    }

    /**
     * Re-runs the rules over every stored item except those an LLM has
     * classified. Called on startup so that an edit of
     * {@code event-scoring.yaml} or of a source's kind reaches posts saved
     * earlier — the text is on file, so nothing has to be fetched again.
     * <p>
     * Loads all such items into memory; fine for thousands of posts, to be
     * paged if the table grows well beyond that.
     *
     * @return how many items changed status
     */
    @Transactional
    public int reclassifyRuleBased() {
        List<RawItemEntity> items = rawItemRepository.findAllNotClassifiedBy(ClassifiedBy.LLM);
        int changed = 0;
        for (RawItemEntity item : items) {
            if (classify(item)) {
                changed++;
            }
        }
        log.info("Reclassified {} raw items by rules, {} changed status", items.size(), changed);
        return changed;
    }
}
