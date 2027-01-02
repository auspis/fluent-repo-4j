package ch.lazymaple.f4j.repo.testsupport.example;

import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.testsupport.domain.User;

public interface FunctionalUserCrudRepository extends FunctionalCrudRepository<User, Long> {}
