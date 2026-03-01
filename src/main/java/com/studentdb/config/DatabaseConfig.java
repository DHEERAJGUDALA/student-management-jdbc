package com.studentdb.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class DatabaseConfig {
 private static final HikariDataSource dataSource;

 static{
     Properties props = new Properties();
     try(InputStream input = DatabaseConfig.class.getClassLoader().getResourceAsStream("database.properties")){
         if(input==null){
             throw new RuntimeException("database.properties not found on classpath");
         }
         props.load(input);
     }catch(IOException e){
         throw new RuntimeException("Failed to load database.properties",e);
     }

  }
}
