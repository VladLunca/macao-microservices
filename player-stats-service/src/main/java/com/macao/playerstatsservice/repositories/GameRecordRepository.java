package com.macao.playerstatsservice.repositories;

import com.macao.playerstatsservice.documents.GameRecord;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface GameRecordRepository extends MongoRepository<GameRecord, String> {

    List<GameRecord> findTop10ByPlayersPlayerIdOrderByEndedAtDesc(String playerId);
}
