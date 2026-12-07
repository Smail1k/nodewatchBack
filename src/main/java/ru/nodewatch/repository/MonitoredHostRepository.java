package ru.nodewatch.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.nodewatch.entity.MonitoredHost;
public interface MonitoredHostRepository extends JpaRepository<MonitoredHost, Short> { }
