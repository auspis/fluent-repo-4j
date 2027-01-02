package ch.lazymaple.f4j.repo.testsupport.datasource;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

public interface SecondaryUserRepository extends CrudRepository<User, Long> {}
