package br.com.software.api_clientes.factories;

import java.sql.Connection;
import java.sql.DriverManager;

public class ConnectionFactory {

    private String host;
    private String user;
    private String pass;

    public Connection createConnection() throws Exception {

        host = "jdbc:postgresql://ep-super-rice-b6t4k9b0-pooler.c-2.sa-east-1.aws.neon.tech/neondb";
        user = "neondb_owner";
        pass = "npg_8WaJmOVUM5AY";

        return DriverManager.getConnection(host, user, pass);
    }
}
