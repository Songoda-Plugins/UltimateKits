package com.songoda.ultimatekits.block;

import net.vortexdevelopment.vinject.annotation.component.Repository;
import net.vortexdevelopment.vinject.database.repository.CrudRepository;

@Repository
public interface KitBlockRepository extends CrudRepository<KitBlockEntity, String> {
}
