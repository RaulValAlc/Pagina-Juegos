package com.listajuegos.service;

import com.listajuegos.dto.RankingRequest;
import com.listajuegos.dto.RankingResponse;
import com.listajuegos.entity.LibraryEntry;
import com.listajuegos.entity.Ranking;
import com.listajuegos.exception.BadRequestException;
import com.listajuegos.exception.ConflictException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.RankingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RankingService {

    private static final int MAX_LIST_SIZE = 100;

    private final RankingRepository rankingRepository;
    private final GameService gameService;

    @Transactional(readOnly = true)
    public List<RankingResponse> list(Long userId, String listName) {
        List<Ranking> rankings = listName == null || listName.isBlank()
                ? rankingRepository.findAllForUser(userId)
                : rankingRepository.findList(userId, listName.trim());
        return rankings.stream().map(Mappers::toRanking).toList();
    }

    @Transactional(readOnly = true)
    public List<String> listNames(Long userId) {
        return rankingRepository.findListNames(userId);
    }

    @Transactional
    public RankingResponse add(RankingRequest request, Long userId) {
        String listName = request.listName().trim();
        LibraryEntry entry = gameService.findOwned(request.gameId(), userId);
        if (rankingRepository.existsByUserIdAndListNameAndLibraryEntryId(userId, listName, entry.getId())) {
            throw new ConflictException("Este juego ya está en la lista «" + listName + "»");
        }
        List<Ranking> list = new ArrayList<>(rankingRepository.findList(userId, listName));
        if (list.size() >= MAX_LIST_SIZE) {
            throw new BadRequestException("Una lista puede tener como máximo " + MAX_LIST_SIZE + " juegos");
        }
        int position = request.position() == null ? list.size() + 1 : Math.min(request.position(), list.size() + 1);
        Ranking ranking = Ranking.builder()
                .listName(listName)
                .position(position)
                .user(entry.getUser())
                .libraryEntry(entry)
                .build();
        list.add(position - 1, ranking);
        renumber(list);
        rankingRepository.saveAll(list);
        return Mappers.toRanking(ranking);
    }

    @Transactional
    public void remove(Long rankingId, Long userId) {
        Ranking ranking = findOwned(rankingId, userId);
        List<Ranking> list = new ArrayList<>(rankingRepository.findList(userId, ranking.getListName()));
        list.removeIf(r -> r.getId().equals(rankingId));
        rankingRepository.delete(ranking);
        renumber(list);
    }

    /** Mueve un juego a otra posición desplazando al resto (las posiciones quedan 1..n sin huecos). */
    @Transactional
    public List<RankingResponse> reorder(Long rankingId, int newPosition, Long userId) {
        Ranking ranking = findOwned(rankingId, userId);
        List<Ranking> list = new ArrayList<>(rankingRepository.findList(userId, ranking.getListName()));
        list.removeIf(r -> r.getId().equals(rankingId));
        int index = Math.max(0, Math.min(newPosition - 1, list.size()));
        list.add(index, ranking);
        renumber(list);
        return list.stream().map(Mappers::toRanking).toList();
    }

    private Ranking findOwned(Long id, Long userId) {
        return rankingRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Elemento de ranking no encontrado"));
    }

    private static void renumber(List<Ranking> list) {
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setPosition(i + 1);
        }
    }
}
