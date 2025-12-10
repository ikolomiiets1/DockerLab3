package org.example.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.entity.Station;
import org.example.repository.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class StationService {
    private final StationRepository stationRepository;

    public List<Station> getAllStations() {
        log.info("Fetching all stations");
        List<Station> stations = stationRepository.findAll();
        log.info("Found {} stations", stations.size());
        return stations;
    }

    public Station getStationById(Long id) {
        log.info("Fetching station with id: {}", id);
        return stationRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Station not found with id: {}", id);
                    return new RuntimeException("Station not found with id: " + id);
                });
    }

    @Transactional
    public Station createStation(Station station) {
        log.info("Creating new station: {}", station.getName());
        Station saved = stationRepository.save(station);
        log.info("Station created successfully with id: {}", saved.getId());
        return saved;
    }

    @Transactional
    public Station updateStation(Long id, Station stationDetails) {
        log.info("Updating station with id: {}", id);
        Station station = getStationById(id);
        station.setName(stationDetails.getName());
        station.setCity(stationDetails.getCity());
        station.setRegion(stationDetails.getRegion());
        Station updated = stationRepository.save(station);
        log.info("Station updated successfully: {}", id);
        return updated;
    }

    @Transactional
    public void deleteStation(Long id) {
        log.info("Deleting station with id: {}", id);
        Station station = getStationById(id);
        stationRepository.delete(station);
        log.info("Station deleted successfully: {}", id);
    }
}

