package ch.lazymaple.f4j.repo.functional;

import java.util.List;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

@NoRepositoryBean
public interface FunctionalWriteRepository<T, ID> extends Repository<T, ID> {

    <S extends T> Result<S> save(S entity);

    <S extends T> Result<List<S>> saveAll(Iterable<S> entities);

    Result<Boolean> deleteById(ID id);

    Result<Boolean> delete(T entity);

    Result<Long> deleteAllById(Iterable<? extends ID> ids);

    Result<Long> deleteAll(Iterable<? extends T> entities);

    Result<Long> deleteAll();
}
