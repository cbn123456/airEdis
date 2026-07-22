package com.airedis.dao.mapper;

import org.apache.ibatis.annotations.*;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface FlightMapper {

    @Select("SELECT f.flight_id AS id, f.aircraft_id AS aircraftId, " +
            "f.flight_num AS flightNum, " +
            "a.registration AS tail, a.model AS model, " +
            "f.departure AS dep, f.arrival AS arr, " +
            "f.scheduled_time AS scheduledTime, f.status " +
            "FROM flight f JOIN aircraft a ON f.aircraft_id = a.aircraft_id " +
            "ORDER BY CASE WHEN f.status IN ('已安排','SCHEDULED') THEN 0 ELSE 1 END, " +
            "CASE WHEN f.status IN ('已安排','SCHEDULED') THEN UNIX_TIMESTAMP(f.scheduled_time) ELSE -UNIX_TIMESTAMP(f.scheduled_time) END")
    List<Map<String, Object>> findActiveFlights();

    @Insert("INSERT INTO flight (flight_num, aircraft_id, departure, arrival, scheduled_time, status) " +
            "VALUES(#{flightNum}, #{aircraftId}, #{dep}, #{arr}, #{scheduledTime}, '已安排') " +
            "ON DUPLICATE KEY UPDATE aircraft_id=VALUES(aircraft_id), departure=VALUES(departure), " +
            "arrival=VALUES(arrival), scheduled_time=VALUES(scheduled_time), status='已安排'")
    int insertFlight(@Param("flightNum") String flightNum, @Param("aircraftId") int aircraftId,
                     @Param("dep") String dep, @Param("arr") String arr,
                     @Param("scheduledTime") String scheduledTime);

    @Update("UPDATE flight SET status = #{status} WHERE flight_id = #{flightId}")
    int updateStatus(@Param("flightId") int flightId, @Param("status") String status);

    @Select("SELECT COUNT(*) FROM flight WHERE status = '已安排'")
    int countScheduled();

    @Select("SELECT aircraft_id AS id, registration, model, airline FROM aircraft WHERE is_active = 1")
    List<Map<String, Object>> findAllAircrafts();
}
