package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Room;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @Override
    @EntityGraph(attributePaths = {"location", "equipments"})
    List<Room> findAll();

    @Override
    @EntityGraph(attributePaths = {"location", "equipments"})
    Optional<Room> findById(Long id);

    @EntityGraph(attributePaths = {"location", "equipments"})
    List<Room> findByLocationId(Long locationId);

    @EntityGraph(attributePaths = {"location", "equipments"})
    List<Room> findByLocationIdAndActiveTrue(Long locationId);

    /**
     * Bloqueo pesimista sobre la fila de la sala (SELECT ... FOR UPDATE)
     * para serializar reservas concurrentes sobre la misma sala (RN-01).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Room r JOIN FETCH r.location WHERE r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    boolean existsByLocationIdAndNameIgnoreCase(Long locationId, String name);

    boolean existsByLocationIdAndNameIgnoreCaseAndIdNot(Long locationId, String name, Long id);

    boolean existsByLocationId(Long locationId);

    boolean existsByEquipmentsId(Long equipmentId);
}
