(ns rts.application.commands
  (:require
   [rts.domain.economy :refer [food-consumption yields]]
   [rts.domain.grid :refer [in-bounds? terrain-at]]
   [rts.domain.movement :refer [step-unit-on-path]]
   [rts.domain.pathfinding :refer [find-path]]
   [rts.domain.state :refer [evolve]]
   [rts.domain.terrain :refer [passable?]]
   [rts.domain.time :refer [day-passed? season-of]]))

(defn require-unit [units unit-id]
  (when-not (contains? units unit-id)
    {:error :unit-not-found}))

(defn decide [state command]
  (let [{:keys [unit-id to at unit-type]} command
        {:keys [units grid]} state
        unit (units unit-id)]
    (case (:cmd command)
      :tick (let [tick (get-in state [:time :tick] 0)
                  movements (mapcat #(step-unit-on-path % grid) (vals units))
                  gathered (->> (vals units)
                                (filter #(and (= :forager (:type %))
                                              (= :forest (terrain-at grid (:position %)))
                                              (not (seq (:path %))) ; not moving
                                              ))
                                (map (fn [_] {:type :food-gathered :amount ((season-of tick) yields)}))
                                (filter (comp pos? :amount)))
                  meals (when (and (day-passed? tick) (seq units))
                          [{:type :food-consumed :amount (food-consumption units)}])]
              (-> [{:type :time-passed}]
                  (into movements)
                  (into gathered)
                  (into meals)))
      :spawn-unit (cond (contains? units unit-id)
                        {:error :unit-id-taken}
                        (not (in-bounds? at (:width grid) (:height grid)))
                        {:error :out-of-bounds}
                        :else
                        [{:type :unit-spawned
                          :unit-id unit-id
                          :unit-type unit-type
                          :position at}])
      :move-unit (or (require-unit units unit-id)
                     (cond (not (in-bounds? to (:width grid) (:height grid)))
                           {:error :out-of-bounds}
                           ;;  (not (adjacent? to (:position unit)))
                           ;;  {:error :too-far}
                           ;;  (not (passable? (terrain-at grid to)))
                           ;;  {:error :impassable}
                           :else
                           (let [path (find-path grid #(passable? (terrain-at grid %)) (:position unit) to)]
                             (if (some? path) [{:type :unit-destination-calculated
                                                :unit-id unit-id
                                                :path (rest path)}]
                                 {:error :unreachable}))
                           ;;  [{:type :unit-moved
                           ;;    :unit-id unit-id
                           ;;    :position to}]
                           ))
      :forage (or (require-unit units unit-id)
                  (cond (not= :forager (:type unit))
                        {:error :not-a-forager}
                        (not= :forest (terrain-at grid (:position unit)))
                        {:error :nothing-to-forage}
                        :else
                        [{:type :food-gathered
                          :amount 1}]))
      {:error :unknown-command})))

(defn handle [state command]
  (let [result (decide state command)]
    (if (:error result)
      result
      {:state (reduce evolve state result)
       :events result})))