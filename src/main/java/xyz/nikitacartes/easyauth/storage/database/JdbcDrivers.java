package xyz.nikitacartes.easyauth.storage.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
//? if forge {
/*import net.minecraftforge.fml.ModList;
import xyz.nikitacartes.easyauth.EasyAuth;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Driver;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
*///?}

/**
 * Opens JDBC connections.
 * <p>
 * On Forge every mod jar is a Java module, and two modules cannot contain the same package: bundling the JDBC drivers
 * as nested jars stops the server from starting next to a mod that ships its own copy (e.g. GriefLogger with
 * org.sqlite and com.mysql.cj). So they are stored as plain resources and loaded by a class loader of their own.
 * sqlite-jdbc cannot be relocated instead, because its native library is bound to the org.sqlite class names.
 */
final class JdbcDrivers {
    private JdbcDrivers() {
    }

    //? if forge {
    /*private static final Map<String, Driver> DRIVERS = new HashMap<>();

    static Connection connect(String driverClass, String library, String url, String user, String password) throws ClassNotFoundException, SQLException {
        Properties properties = new Properties();
        if (user != null) {
            properties.setProperty("user", user);
        }
        if (password != null) {
            properties.setProperty("password", password);
        }
        // DriverManager is not used: it hides drivers whose class loader differs from the caller's.
        Connection connection = load(driverClass, library).connect(url, properties);
        if (connection == null) {
            throw new SQLException("Driver " + driverClass + " does not accept the database URL");
        }
        return connection;
    }

    private static synchronized Driver load(String driverClass, String library) throws ClassNotFoundException, SQLException {
        Driver driver = DRIVERS.get(driverClass);
        if (driver != null) {
            return driver;
        }
        try {
            Path source = ModList.get().getModFileById("easyauth").getFile().findResource("META-INF", "easyauth-jdbc", library + ".jar");
            Path directory = Path.of(EasyAuth.gameDirectory + "/EasyAuth/libs");
            Files.createDirectories(directory);
            Path jar = directory.resolve(library + ".jar");
            Files.copy(source, jar, StandardCopyOption.REPLACE_EXISTING);
            // Platform parent: the game class loader would hand out another mod's copy of the driver.
            // The loader stays open for as long as the server runs.
            URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            driver = (Driver) loader.loadClass(driverClass).getDeclaredConstructor().newInstance();
        } catch (IOException e) {
            throw new SQLException("Could not extract the JDBC driver " + library, e);
        } catch (ClassNotFoundException e) {
            throw e;
        } catch (ReflectiveOperationException e) {
            throw new SQLException("Could not create the JDBC driver " + driverClass, e);
        }
        DRIVERS.put(driverClass, driver);
        return driver;
    }
    *///?} else {
    static Connection connect(String driverClass, String library, String url, String user, String password) throws ClassNotFoundException, SQLException {
        Class.forName(driverClass);
        return DriverManager.getConnection(url, user, password);
    }
    //?}
}
