package com.airedis.dao.mapper;

import com.airedis.entity.DispatchRecord;
import org.apache.ibatis.annotations.*;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface DispatchRecordMapper {

    @Insert("INSERT INTO dispatch_record (flight_id, aircraft_id, op_id, status, dispatch_time) " +
            "VALUES (#{flightId}, #{aircraftId}, #{opId}, #{status}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "dispatchId", keyColumn = "dispatch_id")
    int insert(DispatchRecord record);

    @Select("SELECT * FROM dispatch_record WHERE dispatch_id = #{dispatchId}")
    DispatchRecord findById(@Param("dispatchId") Integer dispatchId);

    @Update("UPDATE dispatch_record SET status = #{status} WHERE dispatch_id = #{dispatchId}")
    int updateStatus(@Param("dispatchId") Integer dispatchId, @Param("status") String status);

    @Update("UPDATE dispatch_record SET confirm_time = NOW() WHERE dispatch_id = #{dispatchId}")
    int confirm(@Param("dispatchId") Integer dispatchId);

    @Select("SELECT status, COUNT(*) AS cnt FROM dispatch_record GROUP BY status")
    List<Map<String, Object>> countByStatus();

    @Select("SELECT dr.*, " +
            "f.flight_num AS flightNum, " +
            "a.registration AS aircraftReg, a.model AS aircraftModel, " +
            "u.real_name AS opName, u.real_name AS engineerName, u.engineer_id AS opLicense, " +
            "ss.wheel_temp AS brakeTempAtRelease, " +
            "ss.temp AS ambientTempAtRelease, " +
            "ss.hum AS ambientHumidityAtRelease, " +
            "ss.baro_pressure AS baroPressure, " +
            "ss.vis AS visibility, ss.rainfall, ss.vib, ss.tilt, ss.smoke, ss.flame " +
            "FROM dispatch_record dr " +
            "LEFT JOIN flight f ON dr.flight_id = f.flight_id " +
            "LEFT JOIN aircraft a ON dr.aircraft_id = a.aircraft_id " +
            "LEFT JOIN user u ON dr.op_id = u.user_id " +
            "LEFT JOIN system_status ss ON dr.dispatch_id = ss.dispatch_id " +
            "ORDER BY dr.dispatch_time DESC LIMIT #{limit}")
    List<DispatchRecord> findRecent(@Param("limit") int limit);
}
