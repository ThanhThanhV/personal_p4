package com.xdp.po.repository;

import com.xdp.po.model.ItemPriceBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface ItemPriceBankRepo extends JpaRepository<ItemPriceBank, Long> {
    List<ItemPriceBank> findByCompanyIdAndSupplierIn(Long companyId, Set<String> suppliers);
    List<ItemPriceBank> findByCompanyIdAndSupplier(Long companyId, String supplier);
}
