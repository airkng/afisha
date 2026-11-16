package ru.app.events.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.events.dto.VenueDefinition;
import ru.app.events.util.VenueDictionaryLoader;
import ru.app.events.util.Words;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.VenueAliasEntity;
import ru.app.persistence.VenueEntity;
import ru.app.persistence.repository.SourceRepository;
import ru.app.persistence.repository.VenueAliasRepository;
import ru.app.persistence.repository.VenueRepository;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brings the venue tables in line with {@code venues.yaml}, so the file
 * is where venues are edited:
 * <ul>
 *   <li>a venue is created or updated by its code;</li>
 *   <li>its aliases become exactly those in the file;</li>
 *   <li>a source listed under {@code default-for} gets the venue as its
 *       default, and a source no longer listed loses it.</li>
 * </ul>
 * A venue removed from the file stays in the database: events may refer
 * to it. Venues and aliases added by hand to venues that are not in the
 * file are left alone.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VenueDictionarySyncService {

    private static final String DICTIONARY_RESOURCE = "venues.yaml";

    private final VenueRepository venueRepository;
    private final VenueAliasRepository venueAliasRepository;
    private final SourceRepository sourceRepository;

    @Transactional
    public void sync() {
        List<VenueDefinition> definitions = loadDictionary();

        Set<Long> dictionaryVenueIds = new HashSet<>();
        Map<String, VenueEntity> venueByAlias = new HashMap<>();
        Map<String, VenueEntity> defaultVenueBySourceCode = new HashMap<>();

        for (VenueDefinition definition : definitions) {
            VenueEntity venue = venueRepository.findByCode(definition.code()).orElseGet(VenueEntity::new);
            venue.setCode(definition.code());
            venue.setName(definition.name());
            venue.setAddress(definition.address());
            venue = venueRepository.save(venue);

            dictionaryVenueIds.add(venue.getId());
            for (String alias : definition.aliases()) {
                venueByAlias.put(Words.joined(alias), venue);
            }
            for (String sourceCode : definition.defaultForSources()) {
                defaultVenueBySourceCode.put(sourceCode, venue);
            }
        }

        syncAliases(venueByAlias, dictionaryVenueIds);
        syncSourceDefaults(defaultVenueBySourceCode, dictionaryVenueIds);
        log.info("Venue dictionary synced: {} venues", definitions.size());
    }

    private void syncAliases(Map<String, VenueEntity> venueByAlias, Set<Long> dictionaryVenueIds) {
        Map<String, VenueEntity> missing = new HashMap<>(venueByAlias);

        for (VenueAliasEntity existing : venueAliasRepository.findAll()) {
            VenueEntity owner = missing.remove(existing.getAlias());
            if (owner != null) {
                existing.setVenue(owner);
            } else if (dictionaryVenueIds.contains(existing.getVenue().getId())) {
                venueAliasRepository.delete(existing);
            }
        }

        missing.forEach((alias, venue) -> {
            VenueAliasEntity created = new VenueAliasEntity();
            created.setVenue(venue);
            created.setAlias(alias);
            venueAliasRepository.save(created);
        });
    }

    private void syncSourceDefaults(Map<String, VenueEntity> defaultVenueBySourceCode, Set<Long> dictionaryVenueIds) {
        Set<String> unknownSources = new HashSet<>(defaultVenueBySourceCode.keySet());

        for (SourceEntity source : sourceRepository.findAll()) {
            VenueEntity wanted = defaultVenueBySourceCode.get(source.getCode());
            unknownSources.remove(source.getCode());
            if (wanted != null) {
                source.setDefaultVenue(wanted);
            } else if (source.getDefaultVenue() != null && dictionaryVenueIds.contains(source.getDefaultVenue().getId())) {
                source.setDefaultVenue(null);
            }
        }

        if (!unknownSources.isEmpty()) {
            log.warn("venues.yaml names sources that are not in the source table: {}", unknownSources);
        }
    }

    private List<VenueDefinition> loadDictionary() {
        try (InputStream yaml = new ClassPathResource(DICTIONARY_RESOURCE).getInputStream()) {
            return VenueDictionaryLoader.load(yaml);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + DICTIONARY_RESOURCE, e);
        }
    }
}
