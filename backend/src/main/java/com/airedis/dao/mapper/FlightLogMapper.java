package com.airedis.dao.mapper;

import com.airedis.entity.FlightLog;
import org.apache.ibatis.annotations.*;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface FlightLogMapper {

    @Insert("INSERT INTO flight_log (dispatch_id, aircraft_id, flight_id, landing_count, remarks) " +
            "VALUES (#{dispatchId}, #{aircraftId}, #{flightId}, #{landingCount}, #{remarks})")
    @Options(useGeneratedKeys = true, keyProperty = "logId")
    int insert(FlightLog log);

    @Select("SELECT * FROM flight_log WHERE dispatch_id = #{dispatchId}")
    List<FlightLog> findByDispatchId(@Param("dispatchId") Integer dispatchId);
}
