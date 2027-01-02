package ch.lazymaple.f4j.repo.functional;

import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface FunctionalCrudRepository<T, ID>
        extends FunctionalReadRepository<T, ID>, FunctionalWriteRepository<T, ID> {}
