package com.example.payment;

import org.apache.ibatis.annotations.Mapper;

@Mapper
interface DatabaseProbeMapper {

    String serverVersion();

    int appliedMigrationCount();
}
