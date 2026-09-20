package com.songoda.ultimatekits.reward;

import net.vortexdevelopment.vinject.annotation.component.Repository;
import net.vortexdevelopment.vinject.database.repository.CrudRepository;

import java.util.List;

@Repository
public interface PendingRewardRepository extends CrudRepository<PendingRewardEntity, String> {

    List<PendingRewardEntity> findByPlayerUuid(String playerUuid);
}
