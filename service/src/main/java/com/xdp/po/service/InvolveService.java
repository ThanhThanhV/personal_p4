package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.request.PurGroupRequest;
import com.xdp.po.model.Involve;
import com.xdp.po.model.PurGroup;
import com.xdp.po.repository.InvolveRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@Slf4j
public class InvolveService {

    @Autowired
    InvolveRepo involveRepo;

    @Transactional
    public void updateInvolves(RequestContext context, PurGroupRequest request) {
        //check involves
        if (request != null && request.getInvolves() != null && !request.getInvolves().isEmpty()) {
            Set<Involve> exitsInvolves = involveRepo.findByCompanyIdAndEntityId(context.getCompanyId(), request.getId());
            List<Involve> newInvolves = Involve.of(
                    context,
                    PurGroup.class.getSimpleName(),
                    request.getId(),
                    request.getInvolves()
            );
            Map<String, Involve> existInvolveMapper = exitsInvolves.stream().collect(Collectors.toMap(Involve::getHashKey, involve -> involve));
            Map<String, Involve> newInvolveMapper = newInvolves.stream().collect(Collectors.toMap(Involve::getHashKey, involve -> involve));
            compareInvolves(existInvolveMapper, newInvolveMapper);
        }
    }

    @Transactional
    public Map<String, Object> compareInvolves(Map<String, Involve> exitInvolves, Map<String, Involve> newInvolves) {
        // new involves
        Map<String, Object> history = new ConcurrentHashMap<>();
        Map<String, Involve> added = new HashMap<>(newInvolves);
        added.keySet().removeAll(exitInvolves.keySet());
        log.info("Added Involves: {}", added);
        // remove involves
        Map<String, Involve> removed = new HashMap<>(exitInvolves);
        removed.keySet().removeAll(newInvolves.keySet());
        log.info("Removed Involves: {}", removed);
        // update involves
        Map<String, Involve> updated = newInvolves.entrySet().stream()
                .filter(entry -> exitInvolves.containsKey(entry.getKey()))
                .filter(entry -> !entry.getValue().equals(exitInvolves.get(entry.getKey())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        log.info("Updated Involves: {}", updated);
        if (!removed.isEmpty()) {
            Map<String, Map<String, List<String>>> collect =
                    removed.values().stream()
                            .collect(Collectors.groupingBy(Involve::getInvolveType,
                                    Collectors.groupingBy(Involve::getRole,
                                            Collectors.mapping(Involve::getInvolveId, Collectors.toList())))
                            );
            involveRepo.deleteAll(removed.values());
            history.put("remove", collect);
        }
        if (!added.isEmpty()) {
            Map<String, Map<String, List<String>>> collect =
                    added.values().stream()
                            .collect(Collectors.groupingBy(Involve::getInvolveType,
                                    Collectors.groupingBy(Involve::getRole,
                                            Collectors.mapping(Involve::getInvolveId, Collectors.toList())))
                            );
            involveRepo.saveAll(added.values());
            history.put("add", collect);
        }
        return history;
    }

    @Transactional
    public void saveAll(List<Involve> involve) {
        involveRepo.saveAll(involve);
    }

}
