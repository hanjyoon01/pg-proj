package com.example.mockpg;

import org.apache.ibatis.annotations.Mapper;

@Mapper
interface DatabaseProbeMapper {

    String serverVersion();

    int appliedMigrationCount();
}
