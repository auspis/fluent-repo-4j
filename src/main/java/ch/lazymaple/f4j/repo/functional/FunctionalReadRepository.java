package ch.lazymaple.f4j.repo.functional;

import java.util.List;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

@NoRepositoryBean
public interface FunctionalReadRepository<T, ID> extends Repository<T, ID> {

    OptionalResult<T> findById(ID id);

    Result<Boolean> existsById(ID id);

    Result<List<T>> findAll();

    Result<List<T>> findAllById(Iterable<ID> ids);

    Result<Long> count();
}
