module com.commonvault.commonvault {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    opens com.commonvault.commonvault to javafx.fxml;
    opens com.commonvault.commonvault.acesso to javafx.fxml;
    opens com.commonvault.commonvault.dashboard to javafx.fxml;
    opens com.commonvault.commonvault.model to javafx.base;

    exports com.commonvault.commonvault;
    exports com.commonvault.commonvault.acesso;
    exports com.commonvault.commonvault.dashboard;
    exports com.commonvault.commonvault.model;
    exports com.commonvault.commonvault.persistencia;
    exports com.commonvault.commonvault.exception;
}