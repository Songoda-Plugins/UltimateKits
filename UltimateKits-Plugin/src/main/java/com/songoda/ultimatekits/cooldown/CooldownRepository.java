package com.songoda.ultimatekits.cooldown;

import net.vortexdevelopment.vinject.annotation.component.Repository;
import net.vortexdevelopment.vinject.database.repository.CrudRepository;

import java.util.List;

@Repository
public interface CooldownRepository extends CrudRepository<CooldownEntity, String> {

    List<CooldownEntity> findByPlayerUuid(String playerUuid);

    void deleteByKitKey(String kitKey);
}
